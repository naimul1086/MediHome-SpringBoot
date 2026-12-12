package com.medihome.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;
import org.springframework.web.util.UriUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;

@Configuration
public class FrontendWebMvcConfig implements WebMvcConfigurer {

    private final List<String> frontendBaseUris;

    public FrontendWebMvcConfig() {
        List<String> uris = new ArrayList<>();
        for (String candidate : List.of("frontend", "../frontend")) {
            Path p = Paths.get(candidate).toAbsolutePath().normalize();
            if (Files.isDirectory(p)) {
                String uri = p.toUri().toString();
                if (!uri.endsWith("/")) {
                    uri += "/";
                }
                uris.add(uri);
            }
        }
        uris.add("classpath:/static/");
        this.frontendBaseUris = List.copyOf(uris);
    }

    private String[] subLocations(String subDir) {
        return frontendBaseUris.stream()
                .map(base -> base + subDir)
                .toArray(String[]::new);
    }

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/css/**").addResourceLocations(subLocations("css/"));
        registry.addResourceHandler("/js/**").addResourceLocations(subLocations("js/"));
        registry.addResourceHandler("/assets/**").addResourceLocations(subLocations("assets/"));
        registry.addResourceHandler("/pages/**").addResourceLocations(subLocations("pages/"));
        registry.addResourceHandler("/translations/**").addResourceLocations(subLocations("translations/"));
        registry.addResourceHandler("/index.html").addResourceLocations(frontendBaseUris.toArray(new String[0]));
    }

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addViewController("/").setViewName("forward:/index.html");
        registry.addViewController("/favicon.ico").setViewName("forward:/assets/images/favicon.ico");
        registry.addViewController("/login").setViewName("forward:/pages/login.html");
        registry.addViewController("/signup").setViewName("forward:/pages/signup.html");
        registry.addViewController("/verify").setViewName("forward:/pages/verify.html");
        registry.addViewController("/medicines").setViewName("forward:/pages/medicines.html");
        registry.addViewController("/medicine_details").setViewName("forward:/pages/view-details.html");
        registry.addViewController("/cart").setViewName("forward:/pages/cart.html");
        registry.addViewController("/checkout").setViewName("forward:/pages/checkout.html");
        registry.addViewController("/order_confirmation").setViewName("forward:/pages/order-confirmation.html");
        registry.addViewController("/invoice").setViewName("forward:/pages/invoice.html");
        registry.addViewController("/dashboard").setViewName("forward:/pages/dashboard.html");
        registry.addViewController("/upload_prescription").setViewName("forward:/pages/upload-prescription.html");
        registry.addViewController("/prescription_upload").setViewName("forward:/pages/upload-prescription.html");
        registry.addViewController("/submit_review").setViewName("forward:/pages/review.html");
        registry.addViewController("/about").setViewName("forward:/pages/about.html");
        registry.addViewController("/services").setViewName("forward:/pages/services.html");
        registry.addViewController("/contact").setViewName("forward:/pages/contact.html");
        registry.addViewController("/customer").setViewName("forward:/pages/customer.html");
        registry.addViewController("/admin_dashboard").setViewName("forward:/pages/admin-dashboard.html");
        registry.addViewController("/admin_chat").setViewName("forward:/pages/admin_chat.html");
        registry.addViewController("/coming-soon").setViewName("forward:/pages/coming-soon.html");
    }

    @Controller
    public static class MedicineDetailsRedirectController {
        @GetMapping("/medicine_details/{id}")
        public String redirectMedicineDetails(@PathVariable String id) {
            String encoded = UriUtils.encodeQueryParam(id, StandardCharsets.UTF_8);
            return "redirect:/pages/view-details.html?id=" + encoded;
        }
    }
}
