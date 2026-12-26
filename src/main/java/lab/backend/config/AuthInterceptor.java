package lab.backend.config;

import io.jsonwebtoken.Claims;
import lab.backend.model.User;
import lab.backend.repository.UserRepository;
import lab.backend.util.JwtUtil;
import jakarta.servlet.http.*;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;

@Component
public class AuthInterceptor implements HandlerInterceptor {
    private final JwtUtil jwtUtil;
    private final UserRepository users;

    public AuthInterceptor(JwtUtil jwtUtil, UserRepository users) {
        this.jwtUtil = jwtUtil;
        this.users = users;
    }

    @Override
    public boolean preHandle(HttpServletRequest req, HttpServletResponse resp, Object handler) throws Exception {
        String auth = req.getHeader("Authorization");
        if (auth == null || !auth.startsWith("Bearer ")) {
            resp.setStatus(401); // 没带证：401
            resp.getWriter().write("{\"error\":\"未登录\"}");
            return false;
        }
        try {
            Claims claims = jwtUtil.parse(auth.substring(7)); // 去掉 "Bearer "

            String username = claims.getSubject();
            User dbUser = users.findByUsername(username).orElse(null);
            if (dbUser == null) {
                resp.setStatus(401);
                resp.getWriter().write("{\"error\":\"登录已失效，请重新登录\"}");
                return false;
            }
            Integer tokenVer = claims.get("ver", Integer.class);
            if (tokenVer == null || tokenVer != dbUser.currentTokenVer()) { // 改密后版本对不上：旧 token 作废
                resp.setStatus(401);
                resp.getWriter().write("{\"error\":\"登录已失效，请重新登录\"}");
                return false;
            }

            req.setAttribute("username", username); // 后面接口要用到
            req.setAttribute("role", claims.get("role", String.class));

            // 角色控制：删除学生只允许 admin
            if ("DELETE".equalsIgnoreCase(req.getMethod())
                    && req.getRequestURI().startsWith("/api/students/")
                    && !"admin".equals(req.getAttribute("role"))) {
                resp.setStatus(403);
                resp.getWriter().write("{\"error\":\"无权限，需要管理员\"}");
                return false;
            }
            return true;
        } catch (Exception e) {
            resp.setStatus(401); // 证是假的/过期：401
            resp.getWriter().write("{\"error\":\"登录已失效，请重新登录\"}");
            return false;
        }
    }
}
