package lab.backend.service;

import lab.backend.model.Student;
import lab.backend.repository.StudentRepository;
import lab.backend.util.JsonUtil;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.util.List;

@Service
public class StudentService {
    private final StudentRepository repo;
    private final StringRedisTemplate redis;      // Redis 的「办公室电话」

    public StudentService(StudentRepository repo, StringRedisTemplate redis) {
        this.repo = repo;
        this.redis = redis;
    }

    public List<Student> list() throws Exception {
        String key = "students:list";                 // 键名规范：模块:类型
        String cached = redis.opsForValue().get(key);
        if (cached != null) {
            System.out.println("缓存命中：直接返回");   // 看到这行，就说明生效了
            return JsonUtil.fromJson(cached, List.class);
        }
        List<Student> list = repo.findAll();
        redis.opsForValue().set(key, JsonUtil.toJson(list), Duration.ofMinutes(5));  // 5分钟内有效
        System.out.println("缓存未命中：读库并写缓存");
        return list;
    }

    public Student get(Long id) {
        return repo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "学生不存在"));
    }

    public Student save(Student s) {
        Student saved = repo.save(s);
        redis.delete("students:list");                // 写库后删缓存 —— 口诀第一半
        return saved;
    }

    public Student update(Long id, Student s) {
        Student existing = get(id);
        existing.setName(s.getName());
        existing.setScore(s.getScore());
        Student saved = repo.save(existing);
        redis.delete("students:list");
        return saved;
    }

    public void delete(Long id) throws Exception {
        repo.deleteById(id);
        redis.delete("students:list");                // 写库后删缓存 —— 口诀第一半
    }
}
