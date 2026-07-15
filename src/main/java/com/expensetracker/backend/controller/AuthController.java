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
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.io.IOException;
import java.util.Arrays;
import java.util.Optional;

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
    public String callback(@RequestParam("code") String code) throws Exception {
        GoogleTokenResponse tokenResponse = getFlow().newTokenRequest(code).setRedirectUri(redirectUri).execute();

        // Extract email from the Google ID Token
        GoogleIdToken idToken = tokenResponse.parseIdToken();
        String userEmail = idToken.getPayload().getEmail();
        String refreshToken = tokenResponse.getRefreshToken();

        if (refreshToken == null) {
            return "Error: No refresh token returned. You may need to revoke app access in Google settings and try again.";
        }

        // Save or update user in database
        Optional<User> optionalUser = userRepository.findByEmail(userEmail);
        User user = optionalUser.orElseGet(User::new);
        user.setEmail(userEmail);
        user.setRefreshToken(refreshToken);
        // We do NOT set lastSync here, so the SyncService knows if it's their first time
        userRepository.save(user);

        // Trigger the initial sync immediately after login
        gmailSyncService.syncEmailsForUser(user);

        return "Login successful! Initial email fetch complete. Check your server console.";
    }
}