package bf.jobkibar.subscription.api;

import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ViewControllerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/** Page web d'achat, servie depuis {@code static/premium}. */
@Configuration
class PremiumSiteConfig implements WebMvcConfigurer {

    @Override
    public void addViewControllers(ViewControllerRegistry registry) {
        registry.addRedirectViewController("/premium", "/premium/");
        registry.addViewController("/premium/").setViewName("forward:/premium/index.html");
    }
}
