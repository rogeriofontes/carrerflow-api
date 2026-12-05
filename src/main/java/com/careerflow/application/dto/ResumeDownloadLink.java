package com.careerflow.application.dto;

import java.time.Instant;

public record ResumeDownloadLink(String url, Instant expiresAt) {
}
