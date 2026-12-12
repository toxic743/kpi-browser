package ua.kpi.browser.resource;

import ua.kpi.browser.net.Source;

import java.nio.charset.StandardCharsets;

/** Завантажений (або не завантажений через помилку) ресурс сторінки. */
public abstract class Resource {

    private final String url;
    private final String label;
    private final boolean inline;
    private int statusCode;
    private String contentType = "";
    private byte[] data = new byte[0];
    private String error = "";
    private Source source = Source.INTERNAL;

    protected Resource(ResourceReference reference) {
        this.url = reference.url();
        this.label = reference.label();
        this.inline = reference.isInline();
    }

    public abstract ResourceType getType();

    /** Перехоплювач: підклас може обробити щойно отримані дані (наприклад, декодувати зображення). */
    protected void onLoaded() {
    }

    void fill(int statusCode, String contentType, byte[] data, Source source) {
        this.statusCode = statusCode;
        this.contentType = contentType == null ? "" : contentType;
        this.data = data == null ? new byte[0] : data;
        this.source = source;
        if (isOk()) {
            onLoaded();
        }
    }

    void fail(String error) {
        this.error = error;
    }

    public boolean isOk() {
        return statusCode >= 200 && statusCode < 300;
    }

    public String getUrl() {
        return url;
    }

    /** Адреса зовнішнього ресурсу або підпис вбудованого. */
    public String getLabel() {
        return label;
    }

    public boolean isInline() {
        return inline;
    }

    public int getStatusCode() {
        return statusCode;
    }

    public String getContentType() {
        return contentType;
    }

    public byte[] getData() {
        return data;
    }

    public int getSize() {
        return data.length;
    }

    public String getError() {
        return error;
    }

    public Source getSource() {
        return source;
    }

    public String getText() {
        return new String(data, StandardCharsets.UTF_8);
    }

    @Override
    public String toString() {
        return label;
    }
}
