package lab.backend;

import java.io.IOException;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.net.Socket;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;

/**
 * 后端线 04 第 4 步：手撸最小压测。
 * 连调 50 次 GET /api/students，对比「全走数据库」和「走缓存」两轮的总耗时。
 * 运行前先启动后端（8080）、MySQL 和 lab-redis 容器。
 */
public class CacheBench {
    private static final String BASE = "http://localhost:8080";
    private static final int TIMES = 50;
    private static final String CACHE_KEY = "students:list";

    public static void main(String[] args) throws Exception {
        HttpClient client = HttpClient.newHttpClient();

        // 登录拿 token（/api/students 现在要带 JWT）
        String loginBody = "{\"username\":\"lab\",\"password\":\"12345678\"}";
        HttpResponse<String> loginResp = client.send(
                HttpRequest.newBuilder(URI.create(BASE + "/api/auth/login"))
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(loginBody))
                        .build(),
                HttpResponse.BodyHandlers.ofString());
        String token = loginResp.body().replaceAll(".*\"token\":\"([^\"]+)\".*", "$1");

        HttpRequest req = HttpRequest.newBuilder(URI.create(BASE + "/api/students"))
                .header("Authorization", "Bearer " + token)
                .GET()
                .build();

        // 预热几轮，避免第一次请求的建连/JIT 开销影响对比
        for (int i = 0; i < 5; i++) {
            redisDel(CACHE_KEY);
            client.send(req, HttpResponse.BodyHandlers.ofString());
        }
        client.send(req, HttpResponse.BodyHandlers.ofString());

        // 第一轮：全走数据库（每次请求前删缓存键，保证每次都未命中）
        long dbNanos = 0;
        for (int i = 0; i < TIMES; i++) {
            redisDel(CACHE_KEY);
            long start = System.nanoTime();
            HttpResponse<String> r = client.send(req, HttpResponse.BodyHandlers.ofString());
            dbNanos += System.nanoTime() - start;
            if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
        }

        // 第二轮：走缓存（先请求一次让缓存热起来，再连发 50 次）
        client.send(req, HttpResponse.BodyHandlers.ofString());
        long cacheNanos = 0;
        for (int i = 0; i < TIMES; i++) {
            long start = System.nanoTime();
            HttpResponse<String> r = client.send(req, HttpResponse.BodyHandlers.ofString());
            cacheNanos += System.nanoTime() - start;
            if (r.statusCode() != 200) throw new IllegalStateException("HTTP " + r.statusCode());
        }

        double dbMs = dbNanos / 1_000_000.0;
        double cacheMs = cacheNanos / 1_000_000.0;
        System.out.println("GET /api/students 连续 " + TIMES + " 次：");
        System.out.printf("全走数据库（每次未命中）：总耗时 %.0f ms，平均 %.2f ms/次%n", dbMs, dbMs / TIMES);
        System.out.printf("走缓存（全部命中）：      总耗时 %.0f ms，平均 %.2f ms/次%n", cacheMs, cacheMs / TIMES);
        System.out.printf("缓存快了 %.1f 倍%n", dbMs / Math.max(cacheMs, 0.001));
    }

    // 用 Redis 的 inline 协议删缓存键，免得为压测再引依赖
    private static void redisDel(String key) throws IOException {
        try (Socket s = new Socket("localhost", 6379)) {
            Writer w = new OutputStreamWriter(s.getOutputStream(), StandardCharsets.UTF_8);
            w.write("DEL " + key + "\r\n");
            w.flush();
            s.getInputStream().read();
        }
    }
}
