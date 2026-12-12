package com.medihome.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.boot.web.servlet.context.ServletWebServerApplicationContext;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

import java.net.Inet4Address;
import java.net.InetAddress;
import java.net.NetworkInterface;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

@Component
public class StartupInfoLogger {

    private static final Logger log = LoggerFactory.getLogger(StartupInfoLogger.class);

    private final ServletWebServerApplicationContext webServerContext;

    public StartupInfoLogger(ServletWebServerApplicationContext webServerContext) {
        this.webServerContext = webServerContext;
    }

    @EventListener(ApplicationReadyEvent.class)
    public void logAccessUrls() {
        int port = webServerContext.getWebServer().getPort();
        List<String> lanUrls = new ArrayList<>();
        try {
            for (NetworkInterface nif : Collections.list(NetworkInterface.getNetworkInterfaces())) {
                if (!nif.isUp() || nif.isLoopback() || nif.isVirtual()) {
                    continue;
                }
                for (InetAddress addr : Collections.list(nif.getInetAddresses())) {
                    if (addr instanceof Inet4Address && !addr.isLoopbackAddress() && addr.isSiteLocalAddress()) {
                        lanUrls.add("http://" + addr.getHostAddress() + ":" + port);
                    }
                }
            }
        } catch (Exception ignored) {}

        log.info("==========================================================");
        log.info("MediHome is running! Open in your browser:");
        log.info("  Local:   http://localhost:{}", port);
        for (String url : lanUrls) {
            log.info("  Phone / Same Wi-Fi Network: {}", url);
        }
        log.info("==========================================================");
    }
}
