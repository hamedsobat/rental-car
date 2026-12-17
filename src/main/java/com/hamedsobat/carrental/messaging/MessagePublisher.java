package com.hamedsobat.carrental.messaging;

@FunctionalInterface
public interface MessagePublisher {
    void publish(String payload) throws Exception;
}
