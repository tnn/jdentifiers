package dk.ceti.jdentifiers.spring;

import dk.ceti.jdentifiers.id.ID;
import dk.ceti.jdentifiers.id.IDAble;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.convert.ConversionService;
import org.springframework.format.support.DefaultFormattingConversionService;

import static org.junit.jupiter.api.Assertions.assertEquals;

class ValueInjectionTest {

    interface Organization extends IDAble {
    }

    static class Settings {
        @Value("00000000000000ff")
        ID<Organization> defaultOrganization;
    }

    @Configuration
    @Import(Settings.class)
    static class Config {
        @Bean
        static ConversionService conversionService() {
            var service = new DefaultFormattingConversionService();
            JdentifiersConverters.register(service);
            return service;
        }
    }

    @Test
    void value_injection_uses_conversion_service_bean() {
        try (var context = new AnnotationConfigApplicationContext(Config.class)) {
            assertEquals(ID.fromLong(255L), context.getBean(Settings.class).defaultOrganization);
        }
    }
}
