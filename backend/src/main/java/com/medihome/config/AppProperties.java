package com.medihome.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.ArrayList;
import java.util.List;

@ConfigurationProperties(prefix = "medihome")
public class AppProperties {

    private Jwt jwt = new Jwt();
    private Mail mail = new Mail();
    private Storage storage = new Storage();
    private Cors cors = new Cors();
    private Bootstrap bootstrap = new Bootstrap();

    public static class Jwt {
        private String secret = "";
        private long expirationMs = 86400000L;

        public String getSecret() { return secret; }
        public void setSecret(String secret) { this.secret = secret; }
        public long getExpirationMs() { return expirationMs; }
        public void setExpirationMs(long expirationMs) { this.expirationMs = expirationMs; }
    }

    public static class Mail {
        private String from = "MediHome <noreply@medihome.local>";
        private boolean enabled = false;

        public String getFrom() { return from; }
        public void setFrom(String from) { this.from = from; }
        public boolean isEnabled() { return enabled; }
        public void setEnabled(boolean enabled) { this.enabled = enabled; }
    }

    public static class Storage {
        private String uploadsDir = "storage/uploads";
        private String prescriptionsDir = "storage/prescriptions";

        public String getUploadsDir() { return uploadsDir; }
        public void setUploadsDir(String uploadsDir) { this.uploadsDir = uploadsDir; }
        public String getPrescriptionsDir() { return prescriptionsDir; }
        public void setPrescriptionsDir(String prescriptionsDir) { this.prescriptionsDir = prescriptionsDir; }
    }

    public static class Cors {
        private List<String> allowedOrigins = new ArrayList<>(List.of("http://localhost:3000", "http://127.0.0.1:3000"));

        public List<String> getAllowedOrigins() { return allowedOrigins; }
        public void setAllowedOrigins(List<String> allowedOrigins) { this.allowedOrigins = allowedOrigins; }
    }

    public static class Bootstrap {
        private String adminEmail = "";
        private String adminPassword = "";
        private String adminName = "MediHome Admin";

        public String getAdminEmail() { return adminEmail; }
        public void setAdminEmail(String adminEmail) { this.adminEmail = adminEmail; }
        public String getAdminPassword() { return adminPassword; }
        public void setAdminPassword(String adminPassword) { this.adminPassword = adminPassword; }
        public String getAdminName() { return adminName; }
        public void setAdminName(String adminName) { this.adminName = adminName; }
    }

    public Jwt getJwt() { return jwt; }
    public void setJwt(Jwt jwt) { this.jwt = jwt; }
    public Mail getMail() { return mail; }
    public void setMail(Mail mail) { this.mail = mail; }
    public Storage getStorage() { return storage; }
    public void setStorage(Storage storage) { this.storage = storage; }
    public Cors getCors() { return cors; }
    public void setCors(Cors cors) { this.cors = cors; }
    public Bootstrap getBootstrap() { return bootstrap; }
    public void setBootstrap(Bootstrap bootstrap) { this.bootstrap = bootstrap; }
}
