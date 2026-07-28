package com.expensetracker.backend.controller;

import com.expensetracker.backend.entity.User;
import com.expensetracker.backend.repository.UserRepository;
import com.expensetracker.backend.service.GmailSyncService;
import com.google.api.client.googleapis.auth.oauth2.GoogleAuthorizationCodeFlow;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleTokenResponse;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Date;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    @Value("${google.client.id}")
    private String clientId;

    @Value("${google.client.secret}")
    private String clientSecret;

    @Value("${google.redirect.uri}")
    private String redirectUri;

    private final UserRepository userRepository;
    private final GmailSyncService gmailSyncService;

    public AuthController(UserRepository userRepository, GmailSyncService gmailSyncService) {
        this.userRepository = userRepository;
        this.gmailSyncService = gmailSyncService;
    }

    private GoogleAuthorizationCodeFlow getFlow() {
        return new GoogleAuthorizationCodeFlow.Builder(
                new NetHttpTransport(), GsonFactory.getDefaultInstance(), clientId, clientSecret,
                Arrays.asList("https://www.googleapis.com/auth/gmail.readonly", "email", "profile"))
                .setAccessType("offline")
                .build();
    }

    @GetMapping("/login")
    public void login(HttpServletResponse response) throws IOException {
        var authUrlRequest = getFlow().newAuthorizationUrl();
        authUrlRequest.setRedirectUri(redirectUri);
        authUrlRequest.set("prompt", "consent"); // This replaces the invalid setPrompt()

        response.sendRedirect(authUrlRequest.build());
    }

    @GetMapping("/callback")
    public Map<String, Object> callback(@RequestParam("code") String code) throws Exception {
        GoogleTokenResponse tokenResponse = getFlow().newTokenRequest(code).setRedirectUri(redirectUri).execute();

        // Extract email from the Google ID Token
        GoogleIdToken idToken = tokenResponse.parseIdToken();
        String userEmail = idToken.getPayload().getEmail();
        String refreshToken = tokenResponse.getRefreshToken();
        String tenantId = tenantIdFor(userEmail);
        String apiToken = UUID.randomUUID() + "." + UUID.randomUUID();

        if (refreshToken == null) {
            Map<String, Object> error = new HashMap<>();
            error.put("status", "error");
            error.put("message", "No refresh token returned. You may need to revoke app access in Google settings and try again.");
            return error;
        }

        // Save or update user in database
        Optional<User> optionalUser = userRepository.findByEmail(userEmail);
        User user = optionalUser.orElseGet(User::new);
        user.setEmail(userEmail);
        user.setTenantId(tenantId);
        user.setRefreshToken(refreshToken);
        user.setApiTokenHash(hashToken(apiToken));
        user.setApiTokenIssuedAt(new Date());
        // We do NOT set lastSync here, so the SyncService knows if it's their first time
        userRepository.save(user);

        // Trigger the initial sync immediately after login
        gmailSyncService.syncEmailsForUser(user);

        Map<String, Object> result = new HashMap<>();
        result.put("status", "ok");
        result.put("message", "Login successful! Initial email fetch complete.");
        result.put("email", userEmail);
        result.put("tenantId", tenantId);
        result.put("apiToken", apiToken);
        result.put("authHeader", "X-Expense-Token");
        return result;
    }

    @PostMapping("/google")
    public Map<String, Object> googleLogin(@RequestBody Map<String, Object> request) {
        Map<String, Object> userInfo = (Map<String, Object>) request.get("userInfo");
        String email = userInfo != null && userInfo.get("email") != null
                ? String.valueOf(userInfo.get("email"))
                : request.get("email") == null ? "" : String.valueOf(request.get("email"));

        if (email.isBlank()) {
            throw new IllegalArgumentException("Google account email is required.");
        }

        String tenantId = tenantIdFor(email);
        String apiToken = UUID.randomUUID() + "." + UUID.randomUUID();

        Optional<User> optionalUser = userRepository.findByEmail(email);
        User user = optionalUser.orElseGet(User::new);
        user.setEmail(email);
        user.setTenantId(tenantId);
        user.setApiTokenHash(hashToken(apiToken));
        user.setApiTokenIssuedAt(new Date());
        userRepository.save(user);

        Map<String, Object> result = new HashMap<>();
        result.put("status", "ok");
        result.put("message", "Login successful");
        result.put("email", email);
        result.put("tenantId", tenantId);
        result.put("apiToken", apiToken);
        result.put("authHeader", "X-Expense-Token");
        return result;
    }

    @GetMapping("/context")
    public Map<String, Object> context(
            @RequestHeader(value = "Authorization", required = false) String authorization,
            @RequestHeader(value = "X-Expense-Token", required = false) String expenseToken
    ) {
        String token = extractToken(authorization, expenseToken);
        User user = userRepository.findByApiTokenHash(hashToken(token))
                .orElseThrow(() -> new IllegalArgumentException("Invalid or missing expense token."));

        Map<String, Object> context = new HashMap<>();
        context.put("email", user.getEmail());
        context.put("tenantId", user.getTenantId());
        context.put("apiTokenIssuedAt", user.getApiTokenIssuedAt());
        return context;
    }

    private String extractToken(String authorization, String expenseToken) {
        if (expenseToken != null && !expenseToken.isBlank()) {
            return expenseToken.trim();
        }
        if (authorization != null && authorization.startsWith("Bearer ")) {
            return authorization.substring("Bearer ".length()).trim();
        }
        throw new IllegalArgumentException("Missing expense token.");
    }

    private String tenantIdFor(String email) {
        return "tenant-" + hashToken(email.toLowerCase()).substring(0, 24);
    }

    private String hashToken(String rawToken) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] hash = digest.digest(rawToken.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Unable to initialize token hashing", e);
        }
    }
}