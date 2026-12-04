package com.careerflow.domain.events;

public record EmailRequestedEvent(String to, String subject, String body) {
}
