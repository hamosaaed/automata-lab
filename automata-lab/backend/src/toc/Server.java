package toc;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.*;

public final class Server {
    private static Path webRoot;

    public static void main(String[] args) throws Exception {
        int port = args.length > 0 ? Integer.parseInt(args[0]) : 8080;
        webRoot = Paths.get(args.length > 1 ? args[1] : "frontend").toAbsolutePath().normalize();
        HttpServer s = HttpServer.create(new InetSocketAddress(port), 0);
        s.createContext("/", Server::handle);
        s.setExecutor(java.util.concurrent.Executors.newFixedThreadPool(8));
        s.start();
        System.out.println("Theory of Computation site running at http://localhost:" + port);
    }

    private static void handle(HttpExchange ex) throws IOException {
        try {
            String path = ex.getRequestURI().getPath();
            if (path.startsWith("/api/")) {
                Object res;
                try {
                    Map<String, Object> body = new HashMap<>();
                    if (ex.getRequestMethod().equals("POST")) {
                        String t = new String(readAll(ex.getRequestBody()), StandardCharsets.UTF_8);
                        if (!t.isBlank()) {
                            Object p = Json.parse(t);
                            if (p instanceof Map) {
                                @SuppressWarnings("unchecked") Map<String, Object> m = (Map<String, Object>) p;
                                body = m;
                            }
                        }
                    }
                    res = Api.route(path.substring(5), body);
                } catch (IllegalArgumentException e) {
                    send(ex, 400, "application/json", Json.stringify(Json.obj("error", e.getMessage())).getBytes(StandardCharsets.UTF_8));
                    return;
                } catch (Exception e) {
                    e.printStackTrace();
                    send(ex, 500, "application/json", Json.stringify(Json.obj("error", "Internal error: " + e)).getBytes(StandardCharsets.UTF_8));
                    return;
                }
                send(ex, 200, "application/json", Json.stringify(res).getBytes(StandardCharsets.UTF_8));
                return;
            }
            if (path.equals("/")) path = "/index.html";
            Path f = webRoot.resolve(path.substring(1)).normalize();
            if (!f.startsWith(webRoot) || !Files.isRegularFile(f)) {
                send(ex, 404, "text/plain", "Not found".getBytes(StandardCharsets.UTF_8));
                return;
            }
            String n = f.getFileName().toString();
            String type = n.endsWith(".html") ? "text/html; charset=utf-8" : n.endsWith(".css") ? "text/css; charset=utf-8"
                    : n.endsWith(".js") ? "application/javascript; charset=utf-8" : "application/octet-stream";
            send(ex, 200, type, Files.readAllBytes(f));
        } finally {
            ex.close();
        }
    }

    private static byte[] readAll(InputStream in) throws IOException {
        return in.readAllBytes();
    }

    private static void send(HttpExchange ex, int code, String type, byte[] data) throws IOException {
        ex.getResponseHeaders().set("Content-Type", type);
        ex.getResponseHeaders().set("Cache-Control", "no-store");
        ex.sendResponseHeaders(code, data.length);
        try (OutputStream o = ex.getResponseBody()) {
            o.write(data);
        }
    }
}
