package com.expensetracker.backend.scheduler;

import com.expensetracker.backend.entity.User;
import com.expensetracker.backend.repository.UserRepository;
import com.expensetracker.backend.service.GmailSyncService;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

@Component
public class EmailCronJob {

    private final UserRepository userRepository;
    private final GmailSyncService gmailSyncService;

    public EmailCronJob(UserRepository userRepository, GmailSyncService gmailSyncService) {
        this.userRepository = userRepository;
        this.gmailSyncService = gmailSyncService;
    }

    // Runs every 10 minutes (600,000 milliseconds)
    @Scheduled(fixedRate = 600000)
    public void syncAllUserEmails() {
        System.out.println("--- Starting Scheduled Email Sync ---");

        List<User> users = userRepository.findAll();

        for (User user : users) {
            if (user.getRefreshToken() != null) {
                gmailSyncService.syncEmailsForUser(user);
            }
        }

        System.out.println("--- Finished Scheduled Email Sync ---");
    }
}