package bf.jobkibar;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;

@SpringBootApplication
@ConfigurationPropertiesScan
public class JobkibarApplication {

    public static void main(String[] args) {
        SpringApplication.run(JobkibarApplication.class, args);
    }
}
