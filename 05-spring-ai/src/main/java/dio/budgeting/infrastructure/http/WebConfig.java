package dio.budgeting.infrastructure.http;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
    // JSON bodies are decoded as UTF-8 by Spring Boot by default.
    // If accents still fail, the fix belongs in the request parser, not here.
}
