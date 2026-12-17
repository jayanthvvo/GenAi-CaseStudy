package com.example.demo.dto.request;

import jakarta.validation.constraints.NotBlank;

public class LoginRequest {

    private String email;
    private String username;
    private String usernameOrEmail;

    @NotBlank(message = "Password is required")
    private String password;

    public LoginRequest() {}

    public LoginRequest(String emailOrUsername, String password) {
        this.usernameOrEmail = emailOrUsername;
        this.email = emailOrUsername;
        this.password = password;
    }

    public String getUsernameOrEmail() {
        if (usernameOrEmail != null && !usernameOrEmail.isBlank()) return usernameOrEmail.trim();
        if (email != null && !email.isBlank()) return email.trim();
        if (username != null && !username.isBlank()) return username.trim();
        return "";
    }

    public void setUsernameOrEmail(String usernameOrEmail) {
        this.usernameOrEmail = usernameOrEmail;
    }

    public String getEmail() {
        return getUsernameOrEmail();
    }

    public void setEmail(String email) {
        this.email = email;
        if (this.usernameOrEmail == null) {
            this.usernameOrEmail = email;
        }
    }

    public String getUsername() {
        return getUsernameOrEmail();
    }

    public void setUsername(String username) {
        this.username = username;
        if (this.usernameOrEmail == null) {
            this.usernameOrEmail = username;
        }
    }

    public String getPassword() { return password; }
    public void setPassword(String password) { this.password = password; }
}
