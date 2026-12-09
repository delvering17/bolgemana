package com.bolgemana.mail.support.fixture;

import org.springframework.mail.javamail.JavaMailSenderImpl;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.net.InetAddress;
import java.net.ServerSocket;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.FutureTask;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;

public final class SmtpServerFixture implements AutoCloseable {

    public enum Failure {
        GREETING, RECIPIENT, DATA_REJECTED, DATA_REPLY_LOST, QUIT_TIMEOUT
    }

    private final ServerSocket listener;
    private final FutureTask<Void> exchange;

    public SmtpServerFixture(Failure failure) throws IOException {
        listener = new ServerSocket(0, 1, InetAddress.getLoopbackAddress());
        exchange = new FutureTask<>(() -> {
            try (Socket socket = listener.accept()) {
                socket.setSoTimeout(5000);
                BufferedReader input = new BufferedReader(new InputStreamReader(socket.getInputStream(), StandardCharsets.US_ASCII));
                BufferedWriter output = new BufferedWriter(new OutputStreamWriter(socket.getOutputStream(), StandardCharsets.US_ASCII));
                respond(input, output, failure);
            }
            return null;
        });
        Thread.ofVirtual().start(exchange);
    }

    public JavaMailSenderImpl mailSender() {
        JavaMailSenderImpl sender = new JavaMailSenderImpl();
        sender.setHost(listener.getInetAddress().getHostAddress());
        sender.setPort(listener.getLocalPort());
        sender.getJavaMailProperties().setProperty("mail.smtp.connectiontimeout", "3000");
        sender.getJavaMailProperties().setProperty("mail.smtp.timeout", "2000");
        return sender;
    }

    public void awaitExchange() throws Exception {
        exchange.get(5, TimeUnit.SECONDS);
    }

    @Override
    public void close() throws IOException {
        listener.close();
    }

    private static void respond(BufferedReader input, BufferedWriter output, Failure failure) throws IOException {
        if (failure == Failure.GREETING) {
            reply(output, "421 SMTP service unavailable");
            return;
        }

        reply(output, "220 test SMTP server");
        expectCommand(input, "EHLO ");
        reply(output, "250 test SMTP server");
        expectCommand(input, "MAIL FROM:");
        reply(output, "250 sender accepted");
        expectCommand(input, "RCPT TO:");
        if (failure == Failure.RECIPIENT) {
            rejectAndClose(input, output, "550 recipient rejected");
            return;
        }

        reply(output, "250 recipient accepted");
        expectCommand(input, "DATA");
        reply(output, "354 send message");
        String line = input.readLine();
        while (!".".equals(line)) {
            assertThat(line).isNotNull();
            line = input.readLine();
        }

        switch (failure) {
            case DATA_REJECTED -> rejectAndClose(input, output, "451 message rejected");
            case QUIT_TIMEOUT -> {
                reply(output, "250 message accepted");
                expectCommand(input, "QUIT");
                assertThat(input.readLine()).isNull();
            }
            case DATA_REPLY_LOST -> { }
            default -> throw new IllegalArgumentException("지원하지 않는 SMTP 응답: " + failure);
        }
    }

    private static void rejectAndClose(BufferedReader input, BufferedWriter output, String response) throws IOException {
        reply(output, response);
        expectCommand(input, "RSET");
        reply(output, "250 reset");
        expectCommand(input, "QUIT");
        reply(output, "221 closing");
    }

    private static void expectCommand(BufferedReader input, String expected) throws IOException {
        assertThat(input.readLine()).startsWith(expected);
    }

    private static void reply(BufferedWriter output, String response) throws IOException {
        output.write(response);
        output.write("\r\n");
        output.flush();
    }
}
