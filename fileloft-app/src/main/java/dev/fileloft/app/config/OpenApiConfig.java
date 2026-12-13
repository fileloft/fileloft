package dev.fileloft.app.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/** The title, description and licence shown at the top of the API docs page. */
@Configuration
class OpenApiConfig {

    @Bean
    OpenAPI fileloftOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("Fileloft API")
                        .version("v1")
                        .description("Open, view, edit and convert files in a private session. Files stay in memory "
                                + "and are deleted when the session closes or expires.")
                        .license(new License().name("Apache-2.0").url("https://www.apache.org/licenses/LICENSE-2.0")));
    }
}
