package quizapp;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * A small, dependency-free JSON reader.
 *
 * <p>Objects become {@code Map<String, Object>}, arrays become {@code List<Object>}, and values
 * become {@code String}, {@code Long}, {@code Double}, {@code Boolean} or {@code null}.
 *
 * <p>Quiz files are often written by hand, so the reader also tolerates {@code //} and
 * {@code /* *\/} comments and trailing commas, and its error messages give a line and column.
 */
final class Json {

    /** Malformed input. The message starts with the line and column of the problem. */
    static final class ParseException extends Exception {
        ParseException(String message) {
            super(message);
        }
    }

    private final String src;
    private int pos;

    private Json(String src) {
        this.src = src;
    }

    static Object parse(String text) throws ParseException {
        Json p = new Json(text);
        p.skipWhitespace();
        if (p.pos >= text.length()) {
            throw p.error("The file is empty");
        }
        Object value = p.readValue();
        p.skipWhitespace();
        if (p.pos < text.length()) {
            throw p.error("Unexpected text after the end of the JSON data");
        }
        return value;
    }

    private Object readValue() throws ParseException {
        char c = peek();
        switch (c) {
            case '{':
                return readObject();
            case '[':
                return readArray();
            case '"':
                return readString();
            case 't':
                readWord("true");
                return Boolean.TRUE;
            case 'f':
                readWord("false");
                return Boolean.FALSE;
            case 'n':
                readWord("null");
                return null;
            default:
                if (c == '-' || isDigit(c)) {
                    return readNumber();
                }
                if (pos >= src.length()) {
                    throw error("Unexpected end of file");
                }
                if (c == '\'') {
                    throw error("Text must be in double quotes (\"), not single quotes");
                }
                if (Character.isLetter(c)) {
                    throw error("Unexpected word \"" + bareWord() + "\" (text values need double quotes)");
                }
                throw error("Unexpected character '" + c + "'");
        }
    }

    private Map<String, Object> readObject() throws ParseException {
        Map<String, Object> map = new LinkedHashMap<>();
        pos++; // '{'
        while (true) {
            skipWhitespace();
            if (peek() == '}') { // empty object, or a trailing comma
                pos++;
                return map;
            }
            if (peek() != '"') {
                throw error(pos >= src.length()
                        ? "Unexpected end of file (missing '}')"
                        : "Expected a property name in double quotes");
            }
            String key = readString();
            skipWhitespace();
            if (peek() != ':') {
                throw error("Expected ':' after \"" + key + "\"");
            }
            pos++;
            skipWhitespace();
            map.put(key, readValue());
            skipWhitespace();
            char c = peek();
            if (c == ',') {
                pos++;
            } else if (c == '}') {
                pos++;
                return map;
            } else if (pos >= src.length()) {
                throw error("Unexpected end of file (missing '}')");
            } else {
                throw error("Expected ',' or '}' after the value of \"" + key + "\"");
            }
        }
    }

    private List<Object> readArray() throws ParseException {
        List<Object> list = new ArrayList<>();
        pos++; // '['
        while (true) {
            skipWhitespace();
            if (peek() == ']') { // empty array, or a trailing comma
                pos++;
                return list;
            }
            if (pos >= src.length()) {
                throw error("Unexpected end of file (missing ']')");
            }
            list.add(readValue());
            skipWhitespace();
            char c = peek();
            if (c == ',') {
                pos++;
            } else if (c == ']') {
                pos++;
                return list;
            } else if (pos >= src.length()) {
                throw error("Unexpected end of file (missing ']')");
            } else {
                throw error("Expected ',' or ']' between list items");
            }
        }
    }

    private String readString() throws ParseException {
        int start = pos;
        pos++; // opening quote
        StringBuilder sb = new StringBuilder();
        while (true) {
            if (pos >= src.length()) {
                pos = start;
                throw error("This text is never closed (missing \")");
            }
            char c = src.charAt(pos++);
            if (c == '"') {
                return sb.toString();
            }
            if (c == '\n' || c == '\r') {
                pos = start;
                throw error("This text is not closed before the end of the line (use \\n for a line break)");
            }
            if (c != '\\') {
                sb.append(c);
                continue;
            }
            char e = peek();
            pos++;
            switch (e) {
                case '"': sb.append('"'); break;
                case '\\': sb.append('\\'); break;
                case '/': sb.append('/'); break;
                case 'b': sb.append('\b'); break;
                case 'f': sb.append('\f'); break;
                case 'n': sb.append('\n'); break;
                case 'r': sb.append('\r'); break;
                case 't': sb.append('\t'); break;
                case 'u': sb.append(readHex4()); break;
                default:
                    pos -= 2;
                    throw error("Invalid escape \\" + e + " (to write a backslash, use \\\\)");
            }
        }
    }

    private char readHex4() throws ParseException {
        if (pos + 4 > src.length()) {
            throw error("Incomplete \\u escape");
        }
        int value = 0;
        for (int i = 0; i < 4; i++) {
            int digit = Character.digit(src.charAt(pos + i), 16);
            if (digit < 0) {
                throw error("Invalid \\u escape (expected 4 hex digits)");
            }
            value = value * 16 + digit;
        }
        pos += 4;
        return (char) value;
    }

    private Object readNumber() throws ParseException {
        int start = pos;
        if (peek() == '-') {
            pos++;
        }
        if (!isDigit(peek())) {
            throw error("Invalid number");
        }
        while (isDigit(peek())) {
            pos++;
        }
        boolean integer = true;
        if (peek() == '.') {
            integer = false;
            pos++;
            if (!isDigit(peek())) {
                throw error("Invalid number (expected a digit after '.')");
            }
            while (isDigit(peek())) {
                pos++;
            }
        }
        if (peek() == 'e' || peek() == 'E') {
            integer = false;
            pos++;
            if (peek() == '+' || peek() == '-') {
                pos++;
            }
            if (!isDigit(peek())) {
                throw error("Invalid number exponent");
            }
            while (isDigit(peek())) {
                pos++;
            }
        }
        String number = src.substring(start, pos);
        if (integer) {
            try {
                return Long.parseLong(number);
            } catch (NumberFormatException tooBig) {
                // fall through to double
            }
        }
        return Double.parseDouble(number);
    }

    private void readWord(String word) throws ParseException {
        if (!src.startsWith(word, pos) || Character.isLetterOrDigit(charAt(pos + word.length()))) {
            throw error("Unexpected word \"" + bareWord() + "\" (text values need double quotes)");
        }
        pos += word.length();
    }

    private String bareWord() {
        int end = pos;
        while (end < src.length() && end - pos < 30 && Character.isLetterOrDigit(src.charAt(end))) {
            end++;
        }
        return src.substring(pos, end);
    }

    private void skipWhitespace() throws ParseException {
        while (pos < src.length()) {
            char c = src.charAt(pos);
            if (c == ' ' || c == '\t' || c == '\n' || c == '\r' || c == '﻿' || c == ' ') {
                pos++;
            } else if (c == '/' && charAt(pos + 1) == '/') {
                while (pos < src.length() && src.charAt(pos) != '\n') {
                    pos++;
                }
            } else if (c == '/' && charAt(pos + 1) == '*') {
                int end = src.indexOf("*/", pos + 2);
                if (end < 0) {
                    throw error("Comment is never closed (missing */)");
                }
                pos = end + 2;
            } else {
                return;
            }
        }
    }

    private char peek() {
        return charAt(pos);
    }

    private char charAt(int i) {
        return i < src.length() ? src.charAt(i) : '\0';
    }

    private static boolean isDigit(char c) {
        return c >= '0' && c <= '9';
    }

    private ParseException error(String message) {
        int line = 1;
        int column = 1;
        for (int i = 0; i < Math.min(pos, src.length()); i++) {
            if (src.charAt(i) == '\n') {
                line++;
                column = 1;
            } else {
                column++;
            }
        }
        return new ParseException("Line " + line + ", column " + column + ": " + message);
    }
}
