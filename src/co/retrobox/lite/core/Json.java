package co.retrobox.lite.core;

import java.io.IOException;
import java.io.Reader;

/** Lector JSON secuencial minimo, para recorrer el indice de F-Droid sin cargarlo en memoria. */
public final class Json {
    private final Reader in;
    private final char[] buf = new char[8192];
    private int len, pos;

    public Json(Reader in) { this.in = in; }

    private int raw() throws IOException {
        if (pos == len) {
            len = in.read(buf);
            pos = 0;
            if (len <= 0) { len = 0; return -1; }
        }
        return buf[pos++];
    }

    private int peek() throws IOException {
        while (true) {
            int c = raw();
            if (c < 0) throw new IOException("JSON incompleto");
            if (c > ' ' && c != ',' && c != ':') { pos--; return c; }
        }
    }

    private void expect(char e) throws IOException {
        if (peek() != e) throw new IOException("JSON inesperado, se esperaba " + e);
        pos++;
    }

    public void beginObject() throws IOException { expect('{'); }
    public void beginArray() throws IOException { expect('['); }

    /** true si queda otro elemento; consume el cierre cuando no quedan. */
    public boolean hasNext() throws IOException {
        int c = peek();
        if (c == '}' || c == ']') { pos++; return false; }
        return true;
    }

    public String string() throws IOException {
        expect('"');
        StringBuilder s = new StringBuilder();
        readString(s);
        return s.toString();
    }

    private void readString(StringBuilder s) throws IOException {
        while (true) {
            int c = raw();
            if (c < 0) throw new IOException("Cadena sin cerrar");
            if (c == '"') return;
            if (c == '\\') {
                c = raw();
                if (c == 'n') c = '\n';
                else if (c == 't') c = '\t';
                else if (c == 'r') c = '\r';
                else if (c == 'b') c = '\b';
                else if (c == 'f') c = '\f';
                else if (c == 'u') {
                    char[] h = new char[4];
                    for (int i = 0; i < 4; i++) h[i] = (char) raw();
                    c = Integer.parseInt(new String(h), 16);
                }
            }
            if (s != null) s.append((char) c);
        }
    }

    public long number() throws IOException {
        peek();
        StringBuilder s = new StringBuilder();
        int c;
        while ((c = raw()) >= 0 && "+-.eE0123456789".indexOf(c) >= 0) s.append((char) c);
        if (c >= 0) pos--;
        return (long) Double.parseDouble(s.toString());
    }

    public void skip() throws IOException {
        int depth = 0;
        do {
            int c = peek();
            if (c == '{' || c == '[') { pos++; depth++; }
            else if (c == '}' || c == ']') { pos++; depth--; }
            else if (c == '"') { pos++; readString(null); }
            else {
                while ((c = raw()) >= 0 && c > ' ' && c != ',' && c != '}' && c != ']') { }
                if (c >= 0) pos--;
            }
        } while (depth > 0);
    }
}
