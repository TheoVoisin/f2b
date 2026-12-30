package fr.filbleu.tripupdates.service;

import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

@Component
@ConfigurationProperties(prefix = "filbleu.emel")
public class EmelDisplayProperties {

    private List<String> dailyMessages = List.of();

    public List<String> getDailyMessages() {
        return dailyMessages;
    }

    public void setDailyMessages(List<String> dailyMessages) {
        this.dailyMessages = dailyMessages == null ? List.of() : List.copyOf(dailyMessages);
    }

    public String randomDailyMessage() {
        if (dailyMessages.isEmpty()) {
            throw new IllegalStateException("At least one Emel daily message must be configured");
        }
        int index = java.util.concurrent.ThreadLocalRandom.current().nextInt(dailyMessages.size());
        return dailyMessages.get(index);
    }
}
