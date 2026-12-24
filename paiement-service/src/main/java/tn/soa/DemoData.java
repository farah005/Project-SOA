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
        account("FARAH01", "farah", 50000);
        account("FARAH02", "farah", 100);    // to test a refused payment
    }

    private void account(String numero, String owner, int balance) {
        if (Compte.count("numero", numero) > 0) return;
        Compte a = new Compte();
        a.numero = numero;
        a.proprietaire = owner;
        a.solde = BigDecimal.valueOf(balance);
        a.persist();
    }
}
