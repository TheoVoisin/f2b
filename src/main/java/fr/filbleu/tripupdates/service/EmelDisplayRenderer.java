package fr.filbleu.tripupdates.service;

import fr.filbleu.tripupdates.api.dto.DeviceInfosResult;
import java.io.IOException;
import java.time.LocalDate;
import java.time.ZoneId;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Service
public class EmelDisplayRenderer implements DisplayInterface {

    public static final String ID = "emel";

    private static final ZoneId DISPLAY_ZONE = ZoneId.of("Europe/Paris");

    private final EpaperDisplayRenderer standardRenderer;
    private final EmelDisplayProperties properties;

    public EmelDisplayRenderer(EpaperDisplayRenderer standardRenderer, EmelDisplayProperties properties) {
        this.standardRenderer = standardRenderer;
        this.properties = properties;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String name() {
        return "Emel";
    }

    @Override
    public MediaType contentType() {
        return standardRenderer.contentType();
    }

    @Override
    public byte[] render(DeviceInfosResult infos) throws IOException {
        return standardRenderer.renderEmel(infos, messageFor(LocalDate.now(DISPLAY_ZONE)));
    }

    String messageFor(LocalDate date) {
        if (date.getDayOfMonth() == 17) {
            return "On est le 17 <3";
        }
        return switch (date.getMonthValue() * 100 + date.getDayOfMonth()) {
            case 620 -> "Joyeux Anniversaire mon amour";
            case 1231 -> "A l'année prochaine";
            case 101 -> "Bonne année les p'tits indiens";
            case 906 -> "Pense à souhaiter son anniversaire";
            case 831 -> "Plus qu'une semaine pour son cadeau";
            default -> properties.randomDailyMessage();
        };
    }
}
