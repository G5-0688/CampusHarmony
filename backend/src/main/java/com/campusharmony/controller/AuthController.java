package com.campusharmony.controller;

import com.campusharmony.dao.Database;
import com.campusharmony.security.*;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.Map;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.env.Environment;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/auth")
public class AuthController implements ApplicationRunner {
    private final Database db;
    private final Environment env;

    public AuthController(Database db, Environment env) {
        this.db = db;
        this.env = env;
    }

    // On startup, create the first administrator only if one does not exist.
    @Override
    public void run(ApplicationArguments args) {
        String password = env.getProperty("campus.admin.password");
        if (password == null || password.isBlank()) {
            return;
        }
        if (db.count("SELECT COUNT(*) FROM accounts WHERE role = 'admin'") == 0) {
            String login = env.getProperty("campus.admin.login", "admin");
            if (login.isBlank()) login = "admin";
            db.update("INSERT INTO accounts(login, display_name, role, password_hash) VALUES (?, ?, 'admin', ?)",
                    login, login, Passwords.hash(password));
        }
    }

    public static class Credentials {
        @NotBlank @Size(max = 80) public String identifier;
        @NotBlank @Size(max = 256) public String password;
    }

    @PostMapping("/login")
    @Access("public")
    public Identity login(@Valid @RequestBody Credentials input, HttpServletRequest request) {
        List<Map<String, Object>> accounts = db.rows("SELECT * FROM accounts WHERE login = ?", input.identifier);
        if (accounts.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }
        Map<String, Object> account = accounts.get(0);
        if (!Passwords.matches(input.password, (String) account.get("password_hash"))) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        }

        Identity user = new Identity((String) account.get("login"), (String) account.get("display_name"),
                (String) account.get("role"), (String) account.get("teacher_id"), (Long) account.get("student_id"));
        HttpSession previous = request.getSession(false);
        if (previous != null) {
            previous.invalidate();
        }
        request.getSession(true).setAttribute("user", user);
        return user;
    }

    @GetMapping("/me")
    @Access({"admin", "teacher", "student"})
    public Identity me(@SessionAttribute Identity user) {
        return user;
    }

    @PostMapping("/logout")
    @Access({"admin", "teacher", "student"})
    public void logout(HttpSession session) {
        session.invalidate();
    }
}
