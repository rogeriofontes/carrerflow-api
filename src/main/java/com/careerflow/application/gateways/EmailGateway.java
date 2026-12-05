package com.careerflow.application.gateways;

public interface EmailGateway {

    void send(String to, String subject, String body);
}
