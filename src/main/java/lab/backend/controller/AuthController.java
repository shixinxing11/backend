package lab.backend.controller;

import lab.backend.model.User;
import lab.backend.repository.UserRepository;
import lab.backend.util.JwtUtil;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    private final UserRepository users;
    private final JwtUtil jwtUtil;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    public AuthController(UserRepository users, JwtUtil jwtUtil) {
        this.users = users;
        this.jwtUtil = jwtUtil;
    }

    @PostMapping("/register")
    public Map<String, String> register(@RequestBody User u) {
        if (u.getPassword() == null || u.getPassword().length() < 8) throw new RuntimeException("密码至少 8 位");
        if (users.findByUsername(u.getUsername()).isPresent()) throw new RuntimeException("用户名已被占用");
        u.setPassword(encoder.encode(u.getPassword()));   // 只存哈希
        u.setRole("member");
        u.setTokenVer(0);
        users.save(u);
        return Map.of("message", "注册成功");
    }

    @PostMapping("/login")
    public Map<String, String> login(@RequestBody User u) {
        User dbUser = users.findByUsername(u.getUsername())
                .orElseThrow(() -> new RuntimeException("用户名或密码错误"));
        if (!encoder.matches(u.getPassword(), dbUser.getPassword())) throw new RuntimeException("用户名或密码错误");
        String token = jwtUtil.generate(dbUser.getId(), dbUser.getUsername(), dbUser.getRole(), dbUser.currentTokenVer());
        return Map.of("token", token, "role", dbUser.getRole());
    }

    @PutMapping("/password")
    public Map<String, String> changePassword(@RequestAttribute("username") String username,
                                              @RequestBody Map<String, String> body) {
        User dbUser = users.findByUsername(username)
                .orElseThrow(() -> new RuntimeException("用户不存在"));
        String oldPwd = body.get("oldPassword");
        String newPwd = body.get("newPassword");
        if (oldPwd == null || !encoder.matches(oldPwd, dbUser.getPassword())) throw new RuntimeException("原密码不正确");
        if (newPwd == null || newPwd.length() < 8) throw new RuntimeException("新密码至少 8 位");
        dbUser.setPassword(encoder.encode(newPwd));
        dbUser.setTokenVer(dbUser.currentTokenVer() + 1);   // 版本 +1：此前签发的所有 token 失效
        users.save(dbUser);
        return Map.of("message", "密码已修改，请重新登录");
    }
}
