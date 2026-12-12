package ua.kpi.browser.p2p;

import ua.kpi.browser.net.HttpResponseData;
import ua.kpi.browser.net.PeerLookup;
import ua.kpi.browser.net.Source;
import ua.kpi.browser.storage.CacheEntry;
import ua.kpi.browser.storage.PeerAddress;
import ua.kpi.browser.storage.Storage;

import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.function.Consumer;

/**
 * Вузол однорангової (P2P) мережі браузерів.
 * Кожен вузол рівноправний: він одночасно приймає запити інших вузлів
 * і сам звертається до них. Вузли обмінюються списками сусідів і
 * копіями сторінок зі своїх кешів.
 *
 * <p>Протокол (TCP, одне повідомлення на з'єднання, кодування DataOutputStream):
 * <pre>
 * HELLO port           →  PEERS n (host port)×n     знайомство та обмін сусідами
 * GET url              →  FOUND type len bytes       копія з кешу
 *                         MISSING                    копії немає
 * </pre>
 */
public class PeerNode implements PeerLookup, AutoCloseable {

    private static final int CONNECT_TIMEOUT_MS = 2000;
    private static final int READ_TIMEOUT_MS = 5000;
    private static final int MAX_BODY_BYTES = 10 * 1024 * 1024;

    private final Storage storage;
    private final Set<PeerAddress> peers = ConcurrentHashMap.newKeySet();
    private final ExecutorService workers = Executors.newCachedThreadPool(runnable -> {
        Thread thread = new Thread(runnable, "p2p-worker");
        thread.setDaemon(true);
        return thread;
    });
    private volatile Consumer<String> logger = message -> { };
    private volatile ServerSocket server;
    private volatile int port;

    public PeerNode(Storage storage) {
        this.storage = storage;
        try {
            peers.addAll(storage.peers());
        } catch (RuntimeException e) {
            // без збереженого списку вузол стартує з порожнім переліком сусідів
        }
    }

    public void setLogger(Consumer<String> logger) {
        this.logger = logger;
    }

    public boolean isRunning() {
        return server != null && !server.isClosed();
    }

    public int getPort() {
        return port;
    }

    public List<PeerAddress> getPeers() {
        return new ArrayList<>(peers);
    }

    /** Починає приймати вхідні з'єднання інших вузлів. */
    public synchronized void start(int listenPort) throws IOException {
        if (isRunning()) {
            return;
        }
        ServerSocket socket = new ServerSocket(listenPort);
        server = socket;
        port = socket.getLocalPort();
        Thread acceptor = new Thread(() -> acceptLoop(socket), "p2p-acceptor");
        acceptor.setDaemon(true);
        acceptor.start();
        logger.accept("Вузол запущено на порту " + port);
    }

    public synchronized void stop() {
        if (!isRunning()) {
            return;
        }
        try {
            server.close();
        } catch (IOException ignored) {
            // сокет однаково більше не використовується
        }
        server = null;
        logger.accept("Вузол зупинено");
    }

    private void acceptLoop(ServerSocket socket) {
        while (!socket.isClosed()) {
            try {
                Socket client = socket.accept();
                workers.submit(() -> serve(client));
            } catch (IOException e) {
                if (!socket.isClosed()) {
                    logger.accept("Помилка прийому з'єднання: " + e.getMessage());
                }
            }
        }
    }

    /** Серверна частина вузла: відповідь на одне повідомлення. */
    private void serve(Socket client) {
        try (client;
             DataInputStream in = new DataInputStream(client.getInputStream());
             DataOutputStream out = new DataOutputStream(client.getOutputStream())) {
            client.setSoTimeout(READ_TIMEOUT_MS);
            String command = in.readUTF();
            String remoteHost = client.getInetAddress().getHostAddress();
            switch (command) {
                case "HELLO" -> {
                    int remotePort = in.readInt();
                    List<PeerAddress> known = getPeers();
                    out.writeUTF("PEERS");
                    out.writeInt(known.size());
                    for (PeerAddress peer : known) {
                        out.writeUTF(peer.host());
                        out.writeInt(peer.port());
                    }
                    out.flush();
                    if (remotePort > 0) {
                        remember(new PeerAddress(remoteHost, remotePort));
                        logger.accept("Привітався вузол " + remoteHost + ":" + remotePort);
                    }
                }
                case "GET" -> {
                    String url = in.readUTF();
                    Optional<CacheEntry> entry = storage.getCache(url);
                    if (entry.isPresent()) {
                        out.writeUTF("FOUND");
                        out.writeUTF(entry.get().contentType());
                        out.writeInt(entry.get().body().length);
                        out.write(entry.get().body());
                        logger.accept("Віддано вузлу " + remoteHost + ": " + url);
                    } else {
                        out.writeUTF("MISSING");
                    }
                    out.flush();
                }
                default -> logger.accept("Невідома команда від " + remoteHost + ": " + command);
            }
        } catch (IOException e) {
            logger.accept("Помилка обслуговування вузла: " + e.getMessage());
        }
    }

    /**
     * Клієнтська частина: знайомство з іншим вузлом.
     * У відповідь той надсилає своїх сусідів — так мережа розширюється без центрального сервера.
     */
    public void connect(String host, int peerPort) throws IOException {
        PeerAddress target = new PeerAddress(host, peerPort);
        try (Socket socket = open(target);
             DataOutputStream out = new DataOutputStream(socket.getOutputStream());
             DataInputStream in = new DataInputStream(socket.getInputStream())) {
            out.writeUTF("HELLO");
            out.writeInt(isRunning() ? port : 0);
            out.flush();
            if (!"PEERS".equals(in.readUTF())) {
                throw new IOException("Вузол відповів не за протоколом");
            }
            int count = Math.min(in.readInt(), 1000);
            remember(target);
            for (int i = 0; i < count; i++) {
                PeerAddress neighbour = new PeerAddress(in.readUTF(), in.readInt());
                if (!isSelf(neighbour)) {
                    remember(neighbour);
                }
            }
            logger.accept("Підключено до " + target + ", отримано сусідів: " + count);
        }
    }

    public void forget(PeerAddress peer) {
        peers.remove(peer);
        try {
            storage.removePeer(peer);
        } catch (RuntimeException ignored) {
            // вузол уже прибрано з пам'яті; база оновиться під час наступного збереження
        }
    }

    /** Опитує відомі вузли по черзі, доки хтось не віддасть копію ресурсу. */
    @Override
    public Optional<HttpResponseData> requestFromPeers(String url) {
        for (PeerAddress peer : getPeers()) {
            try (Socket socket = open(peer);
                 DataOutputStream out = new DataOutputStream(socket.getOutputStream());
                 DataInputStream in = new DataInputStream(socket.getInputStream())) {
                out.writeUTF("GET");
                out.writeUTF(url);
                out.flush();
                if (!"FOUND".equals(in.readUTF())) {
                    continue;
                }
                String contentType = in.readUTF();
                int length = in.readInt();
                if (length < 0 || length > MAX_BODY_BYTES) {
                    continue;
                }
                byte[] body = in.readNBytes(length);
                if (body.length != length) {
                    continue;
                }
                logger.accept("Отримано від " + peer + ": " + url);
                return Optional.of(new HttpResponseData(url, 200,
                        Map.of("content-type", contentType), body, Source.PEER));
            } catch (IOException e) {
                logger.accept("Вузол " + peer + " не відповідає: " + e.getMessage());
            }
        }
        return Optional.empty();
    }

    private Socket open(PeerAddress peer) throws IOException {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(peer.host(), peer.port()), CONNECT_TIMEOUT_MS);
        socket.setSoTimeout(READ_TIMEOUT_MS);
        return socket;
    }

    private void remember(PeerAddress peer) {
        if (peers.add(peer)) {
            try {
                storage.savePeer(peer);
            } catch (RuntimeException e) {
                logger.accept("Не вдалося зберегти адресу вузла: " + e.getMessage());
            }
        }
    }

    /** Чи вказує адреса на цей самий вузол (щоб не додати себе до власних сусідів). */
    private boolean isSelf(PeerAddress peer) {
        if (!isRunning() || peer.port() != port) {
            return false;
        }
        try {
            InetAddress address = InetAddress.getByName(peer.host());
            return address.isLoopbackAddress() || address.isAnyLocalAddress()
                    || address.equals(InetAddress.getLocalHost());
        } catch (IOException e) {
            return false;
        }
    }

    @Override
    public void close() {
        stop();
        workers.shutdownNow();
    }
}
