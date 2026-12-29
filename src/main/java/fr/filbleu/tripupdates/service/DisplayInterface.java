package fr.filbleu.tripupdates.service;

import fr.filbleu.tripupdates.api.dto.Device;
import fr.filbleu.tripupdates.api.dto.DeviceInfosResult;
import java.io.IOException;
import org.springframework.http.MediaType;

public interface DisplayInterface {

    String DEFAULT_ID = Device.DEFAULT_INTERFACE_ID;

    String id();

    String name();

    MediaType contentType();

    byte[] render(DeviceInfosResult infos) throws IOException;
}
