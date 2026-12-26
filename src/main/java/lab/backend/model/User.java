package lab.backend.model;

import jakarta.persistence.*;

@Entity
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;
    @Column(unique = true)
    private String username;
    private String password;   // 注意：这里永远存哈希，不存原文
    private String role;       // "admin" / "member"——后续分工用
    private Integer tokenVer;  // token 版本号：改密后 +1，旧 token 全部作废

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }
    public String getUsername() { return username; }
    public void setUsername(String username) { this.username = username; }
    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
    public String getRole() { return role; }
    public void setRole(String role) { this.role = role; }
    public Integer getTokenVer() { return tokenVer; }
    public void setTokenVer(Integer tokenVer) { this.tokenVer = tokenVer; }

    // 老数据该字段为 NULL 时按 0 处理
    public int currentTokenVer() { return tokenVer == null ? 0 : tokenVer; }
}
