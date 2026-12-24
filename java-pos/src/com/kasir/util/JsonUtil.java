package com.kasir.util;

import com.kasir.model.OrderItem;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class JsonUtil {
    private JsonUtil() {
    }

    public static String escape(String s) {
        if (s == null) return "";
        StringBuilder sb = new StringBuilder(s.length() + 8);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"' -> sb.append("\\\"");
                case '\\' -> sb.append("\\\\");
                case '\b' -> sb.append("\\b");
                case '\f' -> sb.append("\\f");
                case '\n' -> sb.append("\\n");
                case '\r' -> sb.append("\\r");
                case '\t' -> sb.append("\\t");
                default -> {
                    if (c < 0x20) {
                        sb.append(String.format("\\u%04x", (int) c));
                    } else {
                        sb.append(c);
                    }
                }
            }
        }
        return sb.toString();
    }

    public static String toItemsJson(List<OrderItem> items) {
        StringBuilder sb = new StringBuilder("[");
        for (int i = 0; i < items.size(); i++) {
            OrderItem item = items.get(i);
            if (i > 0) sb.append(',');
            sb.append('{')
              .append("\"product_id\":\"").append(escape(item.getProductId())).append("\",")
              .append("\"name\":\"").append(escape(item.getName())).append("\",")
              .append("\"price\":").append(item.getPrice()).append(',')
              .append("\"qty\":").append(item.getQty()).append(',')
              .append("\"note\":\"").append(escape(item.getNote())).append("\"")
              .append('}');
        }
        sb.append(']');
        return sb.toString();
    }

    public static List<OrderItem> parseItemsJson(String json) {
        List<OrderItem> result = new ArrayList<>();
        if (json == null || json.isBlank()) return result;
        Parser p = new Parser(json);
        p.skipWs();
        if (!p.consume('[')) return result;
        p.skipWs();
        if (p.consume(']')) return result;

        while (true) {
            Map<String, String> obj = p.readObject();
            String productId = obj.getOrDefault("product_id", "");
            String name = obj.getOrDefault("name", "");
            int price = parseIntSafe(obj.get("price"));
            int qty = parseIntSafe(obj.get("qty"));
            String note = obj.getOrDefault("note", "");
            if (!name.isEmpty()) {
                result.add(new OrderItem(productId, name, price, qty, note));
            }
            p.skipWs();
            if (p.consume(',')) continue;
            p.consume(']');
            break;
        }
        return result;
    }

    private static int parseIntSafe(String raw) {
        if (raw == null || raw.isBlank()) return 0;
        try {
            return (int) Math.round(Double.parseDouble(raw.trim()));
        } catch (NumberFormatException ex) {
            return 0;
        }
    }

    private static final class Parser {
        private final String s;
        private int pos = 0;

        Parser(String s) {
            this.s = s;
        }

        void skipWs() {
            while (pos < s.length() && Character.isWhitespace(s.charAt(pos))) pos++;
        }

        boolean consume(char ch) {
            if (pos < s.length() && s.charAt(pos) == ch) {
                pos++;
                return true;
            }
            return false;
        }

        Map<String, String> readObject() {
            Map<String, String> map = new LinkedHashMap<>();
            skipWs();
            if (!consume('{')) return map;
            skipWs();
            if (consume('}')) return map;
            while (pos < s.length()) {
                skipWs();
                String key = readString();
                skipWs();
                consume(':');
                skipWs();
                String val = readValue();
                map.put(key, val);
                skipWs();
                if (consume(',')) continue;
                consume('}');
                break;
            }
            return map;
        }

        String readString() {
            skipWs();
            if (!consume('"')) return "";
            StringBuilder sb = new StringBuilder();
            while (pos < s.length()) {
                char c = s.charAt(pos++);
                if (c == '"') break;
                if (c == '\\' && pos < s.length()) {
                    char esc = s.charAt(pos++);
                    switch (esc) {
                        case '"' -> sb.append('"');
                        case '\\' -> sb.append('\\');
                        case '/' -> sb.append('/');
                        case 'b' -> sb.append('\b');
                        case 'f' -> sb.append('\f');
                        case 'n' -> sb.append('\n');
                        case 'r' -> sb.append('\r');
                        case 't' -> sb.append('\t');
                        case 'u' -> {
                            if (pos + 4 <= s.length()) {
                                String hex = s.substring(pos, pos + 4);
                                sb.append((char) Integer.parseInt(hex, 16));
                                pos += 4;
                            }
                        }
                        default -> sb.append(esc);
                    }
                } else {
                    sb.append(c);
                }
            }
            return sb.toString();
        }

        String readValue() {
            skipWs();
            if (pos >= s.length()) return "";
            char c = s.charAt(pos);
            if (c == '"') return readString();
            int start = pos;
            while (pos < s.length() && s.charAt(pos) != ',' && s.charAt(pos) != '}') {
                pos++;
            }
            String token = s.substring(start, pos).trim();
            return "null".equals(token) ? "" : token;
        }
    }
}
