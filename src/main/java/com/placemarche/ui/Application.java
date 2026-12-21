package com.placemarche.ui;

import com.placemarche.service.Services;

/** Point d'accès unique aux services pour l'interface (les écrans n'appellent jamais les DAO). */
public final class Application {

    private static Services services;

    private Application() {
    }

    public static synchronized Services services() {
        if (services == null) {
            services = Services.standard();
        }
        return services;
    }
}
