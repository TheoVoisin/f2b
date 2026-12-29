package fr.filbleu.tripupdates.service;

import fr.filbleu.tripupdates.api.dto.DeviceInfosResult;
import java.io.IOException;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;

@Service
public class StandardV2DisplayRenderer implements DisplayInterface {

    public static final String ID = "standard-v2";

    private final EpaperDisplayRenderer standardRenderer;

    public StandardV2DisplayRenderer(EpaperDisplayRenderer standardRenderer) {
        this.standardRenderer = standardRenderer;
    }

    @Override
    public String id() {
        return ID;
    }

    @Override
    public String name() {
        return "Standard V2";
    }

    @Override
    public MediaType contentType() {
        return standardRenderer.contentType();
    }

    @Override
    public byte[] render(DeviceInfosResult infos) throws IOException {
        return standardRenderer.renderStandardV2(infos);
    }
}
