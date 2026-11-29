package dev.olympus;

import dev.olympus.god.Ares;
import dev.olympus.god.Apollo;
import dev.olympus.god.Artemis;
import dev.olympus.god.Athena;
import dev.olympus.god.Dionysus;
import dev.olympus.god.Hades;
import dev.olympus.god.Hermes;
import dev.olympus.god.Poseidon;
import dev.olympus.god.Zeus;

import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;

public class GodRegistry {
    private final Map<String, God> gods = new LinkedHashMap<>();

    public GodRegistry() {
        register(new Zeus());
        register(new Ares());
        register(new Artemis());
        register(new Hades());
        register(new Poseidon());
        register(new Apollo());
        register(new Hermes());
        register(new Athena());
        register(new Dionysus());
        // Add new gods here.
    }

    private void register(God g) { gods.put(g.id(), g); }
    public God get(String id) { return id == null ? null : gods.get(id.toLowerCase()); }
    public Collection<God> all() { return gods.values(); }
}
