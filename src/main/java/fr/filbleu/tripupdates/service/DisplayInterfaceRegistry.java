package fr.filbleu.tripupdates.service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

@Component
public class DisplayInterfaceRegistry {

    private final Map<String, DisplayInterface> interfaces;

    public DisplayInterfaceRegistry(List<DisplayInterface> displayInterfaces) {
        this.interfaces = displayInterfaces.stream()
                .collect(Collectors.toUnmodifiableMap(DisplayInterface::id, Function.identity()));
        if (!interfaces.containsKey(DisplayInterface.DEFAULT_ID)) {
            throw new IllegalStateException("A default display interface must be registered");
        }
    }

    public List<DisplayInterfaceOption> findAll() {
        return interfaces.values().stream()
                .map(displayInterface -> new DisplayInterfaceOption(
                        displayInterface.id(),
                        displayInterface.name(),
                        displayInterface.contentType().toString()))
                .sorted(Comparator.comparing(DisplayInterfaceOption::id))
                .toList();
    }

    public DisplayInterface find(String id) {
        DisplayInterface displayInterface = interfaces.get(id);
        if (displayInterface == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown display interface: " + id);
        }
        return displayInterface;
    }

    public boolean contains(String id) {
        return id != null && interfaces.containsKey(id);
    }
}
