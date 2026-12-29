package fr.filbleu.tripupdates.api.dto;

import com.fasterxml.jackson.annotation.JsonIgnore;
import java.util.List;
import java.util.UUID;

public record Device(
        UUID uuid,
        String name,
        String line,
        String direction,
        String stopId,
        String postalCode,
        List<String> downstreamStopIds,
        String interfaceId) {

    public static final String DEFAULT_INTERFACE_ID = "epaper";

    public Device {
        downstreamStopIds = downstreamStopIds == null ? List.of() : List.copyOf(downstreamStopIds);
        interfaceId = interfaceId == null || interfaceId.isBlank()
                ? DEFAULT_INTERFACE_ID
                : interfaceId;
    }

    public Device(
            UUID uuid,
            String name,
            String line,
            String direction,
            String stopId,
            String postalCode,
            List<String> downstreamStopIds) {
        this(uuid, name, line, direction, stopId, postalCode, downstreamStopIds, DEFAULT_INTERFACE_ID);
    }

    public Device(UUID uuid, String name, String line, String direction, String stopId, String postalCode) {
        this(uuid, name, line, direction, stopId, postalCode, List.of(), DEFAULT_INTERFACE_ID);
    }

    public static Device registered(UUID uuid) {
        return new Device(uuid, uuid.toString(), null, null, null, null, List.of(), DEFAULT_INTERFACE_ID);
    }

    @JsonIgnore
    public boolean isConfigured() {
        return line != null && direction != null && stopId != null && postalCode != null;
    }
}
