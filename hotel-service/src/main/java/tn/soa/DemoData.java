package tn.soa;

import io.quarkus.arc.profile.UnlessBuildProfile;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;

/** Demonstration data, added once at startup (not during tests). */
@ApplicationScoped
@UnlessBuildProfile("test")
public class DemoData {
    @Transactional
    void load(@Observes StartupEvent e) {
        String[] cities = {"Paris", "Istanbul", "Rome", "Dubai"};
        for (String city : cities)
            for (int stars = 3; stars <= 5; stars++) {
                String hotel = (stars == 3 ? "Central " : stars == 4 ? "Grand " : "Royal ") + city;
                int base = 40 * (stars - 2);
                room(hotel, city, stars, "SINGLE", 1, base + 50);
                room(hotel, city, stars, "DOUBLE", 2, base + 100);
                room(hotel, city, stars, "SUITE", 2, base + 250);
                room(hotel, city, stars, "FAMILY", 4, base + 180);
            }
    }

    private void room(String hotel, String city, int stars, String type, int capacity, int price) {
        if (Chambre.count("hotel = ?1 and type = ?2", hotel, type) > 0) return;
        Chambre ch = new Chambre();
        ch.hotel = hotel;
        ch.ville = city;
        ch.etoiles = stars;
        ch.type = type;
        ch.capacite = capacity;
        ch.nombreDispo = 10;
        ch.prix = BigDecimal.valueOf(price);
        ch.persist();
    }
}
