package dhp.tpl.groupstickerfix.spotify;

import android.content.Context;
import android.util.Log;

import java.io.ByteArrayOutputStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Handles AdBlock, Web Playback spoofing and network logging at NativeHttpConnection.send. */
public final class SpotifyHttp {
    private static final String TAG = "RevancedXposed";
    private static final String[] AD_SUBSTRINGS = {"ads", "tracking", "analytics", "crashdump", "ad-logic"};
    private static final String[] AD_PREFIXES = {
            "https://spclient.wg.spotify.com/ads/",
            "https://audio-ak-spotify-com.akamaized.net/audio/ads/",
            "https://cdn.branch.io",
            "https://dealer.g2.spotify.com"
    };
    private static final String WEB_UA = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36";
    private static final Pattern DEVICE_PATH = Pattern.compile("/devices/(hobs_[^/?]+|[^/?]+)");

    private SpotifyHttp() {}

    /** Called on entry to NativeHttpConnection.send when the AdBlock patch is selected. */
    public static boolean processAdBlock(Object request, Object options) {
        if (request == null) return false;
        try {
            String url = readUrl(request);
            if (url != null && isAdUrl(url)) {
                Log.i(TAG, "AdBlocker: Blocked -> " + url);
                return true;
            }
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyHttp.processAdBlock failed", t);
        }
        return false;
    }

    /** Called on entry to NativeHttpConnection.send when the Web Player patch is selected. */
    public static void processWebPlayback(Object request, Object options) {
        if (request == null) return;
        try {
            Context context = SpotifyRuntime.getContext();
            if (context == null) return;
            String deviceId = SpotifyPrefs.get(context)
                    .getString(SpotifyPrefs.KEY_WEB_DEVICE_ID, null);
            if (deviceId == null || deviceId.isEmpty()) return;

            Field urlField = findField(request.getClass(), "url");
            String url = asString(urlField.get(request));
            if (url == null) return;
            if ((containsIgnoreCase(url, "spclient.spotify.com")
                    || containsIgnoreCase(url, "spclient.wg.spotify.com")
                    || containsIgnoreCase(url, "track-playback"))
                    && !containsIgnoreCase(url, "/offline/")) {
                applyWebPlayback(request, urlField, url, deviceId);
            }
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyHttp.processWebPlayback failed", t);
        }
    }

    /** Called on entry to NativeHttpConnection.send when the Network Logger patch is selected. */
    public static void processNetworkLogger(Object request, Object options) {
        if (request == null) return;
        try {
            String url = readUrl(request);
            if (url != null) {
                logRequest(request, url);
            }
        } catch (Throwable t) {
            Log.w(TAG, "SpotifyHttp.processNetworkLogger failed", t);
        }
    }

    private static String readUrl(Object request) throws Exception {
        Field urlField = findField(request.getClass(), "url");
        return asString(urlField.get(request));
    }

    private static boolean isAdUrl(String url) {
        String lower = url.toLowerCase(Locale.ROOT);
        for (String needle : AD_SUBSTRINGS) {
            if (lower.contains(needle)) return true;
        }
        for (String prefix : AD_PREFIXES) {
            if (url.startsWith(prefix)) return true;
        }
        return false;
    }

    private static boolean containsIgnoreCase(String value, String needle) {
        return value.toLowerCase(Locale.ROOT).contains(needle.toLowerCase(Locale.ROOT));
    }

    private static void applyWebPlayback(
            Object request,
            Field urlField,
            String url,
            String deviceId
    ) {
        try {
            String updatedUrl = url;
            if (updatedUrl.contains("/devices/")) {
                Matcher matcher = DEVICE_PATH.matcher(updatedUrl);
                StringBuffer sb = null;
                while (matcher.find()) {
                    String found = matcher.group(1);
                    if (found == null || found.equals(deviceId) || found.startsWith("hobs_")) {
                        continue;
                    }
                    if (sb == null) {
                        sb = new StringBuffer();
                        matcher.reset();
                    }
                    while (matcher.find()) {
                        String segment = matcher.group(1);
                        String replacement = matcher.group();
                        if (segment != null && !segment.equals(deviceId) && !segment.startsWith("hobs_")) {
                            replacement = "/devices/" + deviceId;
                        }
                        matcher.appendReplacement(sb, Matcher.quoteReplacement(replacement));
                    }
                    matcher.appendTail(sb);
                    updatedUrl = sb.toString();
                    break;
                }
                if (!updatedUrl.equals(url)) {
                    urlField.set(request, updatedUrl);
                    Log.i(TAG, "WebPlaybackHook: Spoofed URL ID -> " + updatedUrl);
                    url = updatedUrl;
                }
            }

            Field headersField = findField(request.getClass(), "headers");
            Object headersValue = headersField.get(request);
            if (headersValue == null) return;
            if (headersValue instanceof byte[]) {
                LinkedHashMap<String, String> headers = decodeHeaders((byte[]) headersValue);
                if (headers != null) {
                    headers.put("X-Spotify-Device-ID", deviceId);
                    headers.put("Spotify-Device-ID", deviceId);
                    headers.put("X-Client-Id", "d8a5ed958d274c2e8ee717e6a4b0971d");
                    headers.put("App-Platform", "Web Player");
                    headers.put("User-Agent", WEB_UA);
                    headersField.set(request, encodeHeaders(headers));
                    Log.i(TAG, "WebPlaybackHook: Spoof active for: " + url);
                } else {
                    Log.w(TAG, "WebPlaybackHook: Failed to decode headers");
                }
            } else if (!headersValue.getClass().isArray()) {
                try {
                    // Future-proofing: if the field ever becomes a Java Map.
                    Field mapField = findField(headersValue.getClass(), "map");
                    Object mapValue = mapField.get(headersValue);
                    if (mapValue instanceof Map) {
                        @SuppressWarnings("unchecked")
                        Map<String, String> map = (Map<String, String>) mapValue;
                        LinkedHashMap<String, String> copy = new LinkedHashMap<>(map);
                        copy.put("X-Spotify-Device-ID", deviceId);
                        copy.put("Spotify-Device-ID", deviceId);
                        copy.put("X-Client-Id", "d8a5ed958d274c2e8ee717e6a4b0971d");
                        copy.put("App-Platform", "Web Player");
                        copy.put("User-Agent", WEB_UA);
                        headersField.set(request, copy);
                    }
                } catch (Throwable ignored) {}
            }
        } catch (Throwable t) {
            Log.w(TAG, "WebPlaybackHook: Failed to modify request", t);
        }
    }

    private static LinkedHashMap<String, String> decodeHeaders(byte[] bytes) {
        if (bytes == null) return null;
        try {
            LinkedHashMap<String, String> map = new LinkedHashMap<>();
            int index = 0;
            while (index < bytes.length) {
                int keyEnd = index;
                while (keyEnd < bytes.length && bytes[keyEnd] != 0) keyEnd++;
                if (keyEnd >= bytes.length) return null;
                String key = new String(bytes, index, keyEnd - index, StandardCharsets.UTF_8);
                int valueStart = keyEnd + 1;
                int valueEnd = valueStart;
                while (valueEnd < bytes.length && bytes[valueEnd] != 0) valueEnd++;
                if (valueEnd >= bytes.length) return null;
                String value = new String(bytes, valueStart, valueEnd - valueStart, StandardCharsets.UTF_8);
                map.put(key, value);
                index = valueEnd + 1;
            }
            return map;
        } catch (Throwable t) {
            return null;
        }
    }

    private static byte[] encodeHeaders(Map<String, String> headers) {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        for (Map.Entry<String, String> entry : headers.entrySet()) {
            byte[] key = entry.getKey().getBytes(StandardCharsets.UTF_8);
            byte[] value = (entry.getValue() == null ? "" : entry.getValue()).getBytes(StandardCharsets.UTF_8);
            out.write(key, 0, key.length);
            out.write(0);
            out.write(value, 0, value.length);
            out.write(0);
        }
        return out.toByteArray();
    }

    private static void logRequest(Object request, String url) {
        try {
            String method = asString(readField(request, "method"));
            if (method == null) method = "UNKNOWN";
            StringBuilder sb = new StringBuilder("\n--- SPOTIFY HTTP REQUEST ---\n");
            sb.append("URL: ").append(url).append('\n');
            sb.append("METHOD: ").append(method).append('\n');
            Object rawHeaders = readField(request, "headers");
            if (rawHeaders instanceof byte[]) {
                LinkedHashMap<String, String> headers = decodeHeaders((byte[]) rawHeaders);
                if (headers != null) {
                    for (Map.Entry<String, String> entry : headers.entrySet()) {
                        sb.append("H: ").append(entry.getKey()).append(": ").append(entry.getValue()).append('\n');
                    }
                }
            }
            Object rawBody = readField(request, "body");
            if (rawBody instanceof byte[]) {
                byte[] body = (byte[]) rawBody;
                if (body.length != 0) {
                    String text = new String(body, StandardCharsets.UTF_8);
                    if (text.length() > 500) text = text.substring(0, 500);
                    sb.append("BODY: ").append(text);
                    if (body.length > 500) sb.append("...");
                    sb.append('\n');
                }
            }
            sb.append("----------------------------");
            Log.i(TAG, sb.toString());
        } catch (Throwable ignored) {}
    }

    private static Object readField(Object target, String name) throws Exception {
        return findField(target.getClass(), name).get(target);
    }

    private static String asString(Object value) {
        return value instanceof String ? (String) value : null;
    }

    private static Field findField(Class<?> type, String name) throws NoSuchFieldException {
        Class<?> current = type;
        while (current != null) {
            try {
                Field field = current.getDeclaredField(name);
                field.setAccessible(true);
                return field;
            } catch (NoSuchFieldException ignored) {
                current = current.getSuperclass();
            }
        }
        throw new NoSuchFieldException(name);
    }
}
