package com.trading.gateway.config;

import com.trading.gateway.FixInboundHandler;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.event.ContextClosedEvent;
import org.springframework.context.event.EventListener;
import quickfix.Acceptor;
import quickfix.ConfigError;
import quickfix.DefaultSessionFactory;
import quickfix.RuntimeError;
import quickfix.SessionSettings;
import quickfix.SocketAcceptor;
import quickfix.FileStoreFactory;
import quickfix.SLF4JLogFactory;

import java.io.File;
import java.io.IOException;

/**
 * QuickFIX/J Session Configuration - Initializes and manages FIX protocol
 * acceptor.
 * Reads fix-session.cfg and creates the acceptor bean that listens on port
 * 9876.
 */
@Slf4j
@Configuration
public class FixSessionConfig {

    private Acceptor acceptor;

    /**
     * Creates and starts the QuickFIX/J SocketAcceptor for the FIX gateway.
     * 
     * This bean:
     * 1. Loads SessionSettings from fix-session.cfg
     * 2. Creates necessary data directories
     * 3. Initializes SocketAcceptor with DefaultSessionFactory and
     * FixInboundHandler
     * 4. Starts the acceptor to listen on port 9876
     * 
     * @param fixInboundHandler the FIX Application implementation handling incoming
     *                          messages
     * @return Acceptor listening on port 9876
     * @throws ConfigError  if SessionSettings are invalid
     * @throws RuntimeError if socket binding fails
     */
    @Bean
    public Acceptor createFIXAcceptor(FixInboundHandler fixInboundHandler)
            throws ConfigError, RuntimeError, IOException {

        log.info("Initializing QuickFIX/J Session Configuration...");

        // Load session settings from fix-session.cfg in classpath
        String configPath = "fix-session.cfg";
        log.info("Loading FIX session configuration from: {}", configPath);

        SessionSettings settings = new SessionSettings(
                getClass().getClassLoader().getResourceAsStream(configPath));

        // Create required data directories
        for (java.util.Iterator<quickfix.SessionID> it = settings.sectionIterator(); it.hasNext();) {
            quickfix.SessionID sessionId = it.next();
            try {
                String fileStorePath = settings.getString(sessionId, "FileStorePath");
                String fileLogPath = settings.getString(sessionId, "FileLogPath");
                String socketPort = settings.getString(sessionId, "SocketAcceptPort");
                String beginString = settings.getString(sessionId, "BeginString");

                createDirectoryIfNeeded(fileStorePath);
                createDirectoryIfNeeded(fileLogPath);

                log.info("FIX Session Configuration:");
                log.info("  - Listening port: {}", socketPort);
                log.info("  - Protocol version: {}", beginString);
                log.info("  - Message store path: {}", fileStorePath);
                log.info("  - Log path: {}", fileLogPath);
            } catch (ConfigError e) {
                log.debug("Could not read optional session settings: {}", e.getMessage());
            }
        }

        // Create DefaultSessionFactory with application, message store, and logging
        DefaultSessionFactory sessionFactory = new DefaultSessionFactory(
                fixInboundHandler,
                new FileStoreFactory(settings),
                new SLF4JLogFactory(settings));

        // Create SocketAcceptor using the session factory
        this.acceptor = new SocketAcceptor(sessionFactory, settings);

        try {
            // Start the acceptor - this binds to the socket and begins accepting
            // connections
            acceptor.start();
            log.info("✓ QuickFIX/J SocketAcceptor started successfully");
            log.info("✓ FIX server listening on port 9876");

        } catch (RuntimeError e) {
            log.error("✗ Failed to start FIX acceptor: {}", e.getMessage(), e);
            throw e;
        }

        return acceptor;
    }

    /**
     * Stop the acceptor gracefully when the Spring context is closed.
     * 
     * @param event context closed event
     */
    @EventListener
    public void onContextClosed(ContextClosedEvent event) {
        if (acceptor != null) {
            log.info("Shutting down QuickFIX/J Acceptor...");
            try {
                acceptor.stop();
                log.info("✓ QuickFIX/J Acceptor stopped gracefully");
            } catch (RuntimeError e) {
                log.error("Error stopping acceptor: {}", e.getMessage(), e);
            }
        }
    }

    /**
     * Creates a directory if it doesn't exist.
     * 
     * @param path the directory path to create
     */
    private void createDirectoryIfNeeded(String path) throws IOException {
        File dir = new File(path);
        if (!dir.exists()) {
            if (!dir.mkdirs()) {
                throw new IOException("Failed to create directory: " + path);
            }
            log.debug("Created directory: {}", path);
        }
    }
}
