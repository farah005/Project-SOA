package tn.soa;

import io.quarkus.arc.profile.UnlessBuildProfile;
import io.quarkus.runtime.StartupEvent;
import jakarta.enterprise.context.ApplicationScoped;
import jakarta.enterprise.event.Observes;
import jakarta.transaction.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;

/** Demonstration data, added once at startup (not during tests). */
@ApplicationScoped
@UnlessBuildProfile("test")
public class DemoData {
    @Transactional
    void load(@Observes StartupEvent e) {
        String[] cities = {"Paris", "Istanbul", "Rome", "Dubai"};
        int[] prices = {300, 450, 280, 900};
        int[] hours = {7, 13, 19};
        for (int d = 1; d <= 30; d++) {
            LocalDate date = LocalDate.now().plusDays(d);
            for (int c = 0; c < cities.length; c++)
                for (int h = 0; h < hours.length; h++) {
                    String numero = "TU" + (c + 1) + (h + 1) + "-" + date.toString().substring(5);
                    if (Vol.count("numero", numero) > 0) continue;
                    Vol v = new Vol();
                    v.numero = numero;
                    v.origine = "Tunis";
                    v.destination = cities[c];
                    v.dateDepart = date;
                    v.heureDepart = java.time.LocalTime.of(hours[h], 0);
                    v.siegesDispo = 40;
                    v.prix = BigDecimal.valueOf(prices[c] + 30L * h);
                    v.persist();
                }
        }
    }
}
