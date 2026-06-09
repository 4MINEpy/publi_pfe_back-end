package com.tunisys.pfe2026.config;

import com.google.api.client.googleapis.javanet.GoogleNetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import com.google.api.services.drive.Drive;
import com.google.api.services.drive.DriveScopes;
import com.google.auth.http.HttpCredentialsAdapter;
import com.google.auth.oauth2.GoogleCredentials;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.security.GeneralSecurityException;
import java.util.Collections;

@Configuration
public class GoogleDriveConfig {

    @Value("${google.drive.credentials-path:}")
    private String credentialsPath;

    /**
     * Returns a real Drive client when {@code google.drive.credentials-path} is
     * configured, otherwise a stub bean that defers the failure to the first
     * actual call. This keeps the context bootable in environments that don't
     * have Drive credentials (e.g. local dev) without changing behaviour for
     * environments that do.
     */
    @Bean
    public Drive googleDriveService() throws IOException, GeneralSecurityException {
        if (credentialsPath == null || credentialsPath.isBlank()) {
            return new Drive.Builder(
                    GoogleNetHttpTransport.newTrustedTransport(),
                    GsonFactory.getDefaultInstance(),
                    request -> {
                        throw new IOException(
                                "Google Drive credentials are not configured. "
                                        + "Set google.drive.credentials-path or the "
                                        + "GOOGLE_DRIVE_CREDENTIALS_PATH env var to enable Drive export.");
                    })
                    .setApplicationName("pfe2026")
                    .build();
        }

        GoogleCredentials credentials = GoogleCredentials
                .fromStream(new ClassPathResource(credentialsPath).getInputStream())
                .createScoped(Collections.singleton(DriveScopes.DRIVE));

        return new Drive.Builder(
                GoogleNetHttpTransport.newTrustedTransport(),
                GsonFactory.getDefaultInstance(),
                new HttpCredentialsAdapter(credentials))
                .setApplicationName("pfe2026")
                .build();
    }
}