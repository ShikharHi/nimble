package com.personalai.app;

import java.net.InetAddress;
import java.net.URI;
import java.util.Locale;

/**
 * Allows HTTPS for any provider, but restricts cleartext HTTP to local endpoints.
 * Hostnames are not DNS-resolved: only explicit local names and literal private IPs
 * are accepted, avoiding accidental credential disclosure through public DNS.
 */
public final class ProviderUrlPolicy {
    public static void validate(String baseUrl) {
        if (baseUrl == null || baseUrl.trim().isEmpty()) {
            throw new IllegalArgumentException("Enter an API base URL.");
        }
        final URI uri;
        try {
            uri = new URI(baseUrl.trim());
        } catch (Exception e) {
            throw new IllegalArgumentException("Enter a valid API URL.");
        }
        String scheme = uri.getScheme();
        String host = uri.getHost();
        if (scheme == null || host == null || uri.getUserInfo() != null) {
            throw new IllegalArgumentException("Enter a valid API URL without embedded credentials.");
        }
        if ("https".equalsIgnoreCase(scheme)) return;
        if (!"http".equalsIgnoreCase(scheme)) {
            throw new IllegalArgumentException("The API URL must use HTTPS, or HTTP for a local provider.");
        }
        if (!isLocalHost(host)) {
            throw new IllegalArgumentException("Unencrypted HTTP is allowed only for local providers. Use HTTPS for online providers.");
        }
    }

    public static boolean isLocalHost(String rawHost) {
        if (rawHost == null || rawHost.isEmpty()) return false;
        String host = rawHost.toLowerCase(Locale.ROOT);
        if (host.startsWith("[") && host.endsWith("]")) host = host.substring(1, host.length() - 1);
        while (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        if ("localhost".equals(host) || host.endsWith(".localhost") || host.endsWith(".local")) return true;
        if (host.indexOf(':') >= 0) {
            try {
                byte[] address = InetAddress.getByName(host).getAddress();
                if (address.length != 16) return false;
                boolean loopback = true;
                for (int i = 0; i < 15; i++) if (address[i] != 0) loopback = false;
                loopback = loopback && address[15] == 1;
                boolean uniqueLocal = (address[0] & 0xfe) == 0xfc;
                boolean linkLocal = (address[0] & 0xff) == 0xfe && (address[1] & 0xc0) == 0x80;
                return loopback || uniqueLocal || linkLocal;
            } catch (Exception ignored) {
                return false;
            }
        }
        String[] parts = host.split("\\.", -1);
        if (parts.length != 4) return false;
        int[] octets = new int[4];
        try {
            for (int i = 0; i < 4; i++) {
                if (parts[i].isEmpty() || (parts[i].length() > 1 && parts[i].charAt(0) == '+')) return false;
                octets[i] = Integer.parseInt(parts[i]);
                if (octets[i] < 0 || octets[i] > 255) return false;
            }
        } catch (NumberFormatException e) {
            return false;
        }
        int a = octets[0], b = octets[1];
        return a == 10 || a == 127 || (a == 172 && b >= 16 && b <= 31)
                || (a == 192 && b == 168) || (a == 169 && b == 254);
    }

    private ProviderUrlPolicy() {}
}
