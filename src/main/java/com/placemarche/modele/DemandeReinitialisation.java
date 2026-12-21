package com.placemarche.modele;

import java.time.LocalDateTime;

/** Une demande de réinitialisation de mot de passe encore utilisable (code haché, jamais en clair). */
public record DemandeReinitialisation(long id, long utilisateurId, String codeHash, String sel,
                                      LocalDateTime expireLe, int tentatives) {
}
