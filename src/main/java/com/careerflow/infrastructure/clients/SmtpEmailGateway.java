package com.careerflow.infrastructure.clients;

import com.careerflow.application.gateways.EmailGateway;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.stereotype.Component;

/** Sends through SMTP when {@code careerflow.mail.enabled}; otherwise only logs the recipient and subject. */
@Component
@Slf4j
public class SmtpEmailGateway implements EmailGateway {

    private final ObjectProvider<JavaMailSender> mailSender;
    private final boolean enabled;
    private final String from;

    public SmtpEmailGateway(ObjectProvider<JavaMailSender> mailSender,
                            @Value("${careerflow.mail.enabled:false}") boolean enabled,
                            @Value("${careerflow.mail.from:no-reply@careerflow.local}") String from) {
        this.mailSender = mailSender;
        this.enabled = enabled;
        this.from = from;
    }

    @Override
    public void send(String to, String subject, String body) {
        JavaMailSender sender = mailSender.getIfAvailable();
        if (!enabled || sender == null) {
            log.info("E-mail disabled; skipping '{}' to {}", subject, to);
            return;
        }
        SimpleMailMessage message = new SimpleMailMessage();
        message.setFrom(from);
        message.setTo(to);
        message.setSubject(subject);
        message.setText(body);
        sender.send(message);
    }
}
