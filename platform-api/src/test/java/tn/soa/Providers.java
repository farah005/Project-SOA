package tn.soa;

import com.github.tomakehurst.wiremock.WireMockServer;
import io.quarkus.test.common.QuarkusTestResourceLifecycleManager;
import java.util.Map;

/** One WireMock server simulating the three providers. */
public class Providers implements QuarkusTestResourceLifecycleManager {
    static WireMockServer server;

    @Override
    public Map<String, String> start() {
        server = new WireMockServer(0);
        server.start();
        String url = server.baseUrl();
        return Map.of("quarkus.rest-client.vol.url", url,
                "quarkus.rest-client.hotel.url", url,
                "quarkus.rest-client.pay.url", url);
    }

    @Override
    public void stop() {
        server.stop();
    }
}
