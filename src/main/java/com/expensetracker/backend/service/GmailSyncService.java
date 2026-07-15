package com.expensetracker.backend.service;

import com.expensetracker.backend.entity.User;
import com.expensetracker.backend.repository.UserRepository;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.gmail.Gmail;
import com.google.api.services.gmail.model.ListMessagesResponse;
import com.google.api.services.gmail.model.Message;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.UserCredentials;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import jakarta.mail.Part;
import jakarta.mail.Session;
import jakarta.mail.internet.MimeMessage;
import jakarta.mail.internet.MimeMultipart;
import java.io.ByteArrayInputStream;
import java.util.Base64;
import java.util.Properties;

import java.nio.charset.StandardCharsets;
import java.util.Base64;
import java.util.Date;
import java.util.List;

@Service
public class GmailSyncService {

    @Value("${google.client.id}")
    private String clientId;

    @Value("${google.client.secret}")
    private String clientSecret;

    private final UserRepository userRepository;

    public GmailSyncService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    public void syncEmailsForUser(User user) {
        try {
            // 1. Build credentials using ONLY the Refresh Token
            // This automatically handles getting new access tokens if the old one expired.
            UserCredentials credentials = UserCredentials.newBuilder()
                    .setClientId(clientId)
                    .setClientSecret(clientSecret)
                    .setRefreshToken(user.getRefreshToken())
                    .build();

            Gmail gmailService = new Gmail.Builder(
                    new NetHttpTransport(), GsonFactory.getDefaultInstance(), new HttpCredentialsAdapter(credentials))
                    .setApplicationName("ExpenseTrackerAI")
                    .build();

            // 2. Build the query based on lastSync
            String query = "";
            if (user.getLastSync() != null) {
                long epochSeconds = user.getLastSync().getTime() / 1000;
                query = "after:" + epochSeconds;
            } else {
                // First time login: look back 30 days
                long thirtyDaysAgo = (System.currentTimeMillis() - (30L * 24 * 60 * 60 * 1000)) / 1000;
                query = "after:" + thirtyDaysAgo;
            }

            System.out.println("Fetching emails for " + user.getEmail() + " with query: " + query);

            // 3. Fetch Email IDs
            ListMessagesResponse response = gmailService.users().messages().list("me").setQ(query).execute();
            List<Message> messages = response.getMessages();

            if (messages == null || messages.isEmpty()) {
                System.out.println("No new emails found for " + user.getEmail());
            } else {
                // 4. Fetch and print the RAW content for each new email
                for (Message msg : messages) {
                    // Fetch the full message payload using the ID
                    Message fullMessage = gmailService.users().messages().get("me", msg.getId()).setFormat("RAW").execute();

                    System.out.println("\n========== NEW EMAIL [" + msg.getId() + "] ==========");

                    // Pass fullMessage (not msg) to the extractor!
                    System.out.println(extractPlainTextFromRaw(fullMessage.getRaw()));
                }
            }

            // 5. Update lastSync to current time and save
            user.setLastSync(new Date());
            userRepository.save(user);

        } catch (Exception e) {
            System.err.println("Failed to sync emails for user " + user.getEmail() + ": " + e.getMessage());
        }
    }

//    Below methods are for converting mime format to plain-text
    private String extractPlainTextFromRaw(String rawMime) {
        try {
            // Google sends the raw email in Base64URL format, so we decode it first
            byte[] emailBytes = Base64.getUrlDecoder().decode(rawMime);
            Session session = Session.getDefaultInstance(new Properties(), null);
            MimeMessage mimeMessage = new MimeMessage(session, new ByteArrayInputStream(emailBytes));

            String plainText = getTextFromPart(mimeMessage);
            return plainText != null ? plainText : "[No plain text found in this email]";
        } catch (Exception e) {
            return "Error parsing email text: " + e.getMessage();
        }
    }

    private String getTextFromPart(Part part) throws Exception {
        if (part.isMimeType("text/plain")) {
            return (String) part.getContent();
        } else if (part.isMimeType("multipart/*")) {
            MimeMultipart multipart = (MimeMultipart) part.getContent();
            // Loop through all parts of the email to find the text
            for (int i = 0; i < multipart.getCount(); i++) {
                String text = getTextFromPart(multipart.getBodyPart(i));
                if (text != null) {
                    return text;
                }
            }
        }
        // If it's HTML or an attachment, we ignore it for now
        return null;
    }
}