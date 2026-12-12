package ua.kpi.browser.ui;

import java.awt.Image;
import java.net.URL;
import java.util.Collections;
import java.util.Dictionary;
import java.util.Enumeration;
import java.util.HashMap;
import java.util.Map;

/**
 * Сховище зображень для компонента показу сторінки.
 * Swing шукає картинку за об'єктом URL; тут ключем служить текст адреси,
 * тож пошук не звертається до DNS, а самі картинки беруться з уже
 * завантажених браузером ресурсів, а не качаються вдруге.
 */
final class ImageDictionary extends Dictionary<URL, Image> {

    private final Map<String, Image> images = new HashMap<>();

    void add(String url, Image image) {
        images.put(url, image);
    }

    @Override
    public Image get(Object key) {
        return images.get(String.valueOf(key));
    }

    @Override
    public int size() {
        return images.size();
    }

    @Override
    public boolean isEmpty() {
        return images.isEmpty();
    }

    @Override
    public Enumeration<URL> keys() {
        return Collections.emptyEnumeration();
    }

    @Override
    public Enumeration<Image> elements() {
        return Collections.enumeration(images.values());
    }

    @Override
    public Image put(URL key, Image value) {
        return images.put(String.valueOf(key), value);
    }

    @Override
    public Image remove(Object key) {
        return images.remove(String.valueOf(key));
    }
}
