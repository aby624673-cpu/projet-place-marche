package com.placemarche.service;

import com.placemarche.dao.BoutiqueDao;
import com.placemarche.dao.OffreDao;
import com.placemarche.dao.StatistiqueDao;
import com.placemarche.modele.AccesRefuseException;
import com.placemarche.modele.Boutique;
import com.placemarche.modele.LigneReleve;
import com.placemarche.modele.ReleveVendeur;
import com.placemarche.modele.Role;
import com.placemarche.modele.TableauBordAdmin;
import com.placemarche.modele.TableauBordVendeur;
import com.placemarche.modele.Utilisateur;
import com.placemarche.modele.ValidationException;

import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.SQLException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;

/** EF-23 (relevé vendeur) et EF-31 (tableaux de bord). */
public class ReleveService {

    private static final int LIGNES_MAX = 5000;
    private static final long JOURS_MAX = 366;

    private final StatistiqueDao statistiqueDao;
    private final BoutiqueDao boutiqueDao;
    private final OffreDao offreDao;
    private final com.placemarche.dao.ConsultationDao consultationDao;

    public ReleveService(StatistiqueDao statistiqueDao, BoutiqueDao boutiqueDao, OffreDao offreDao,
                         com.placemarche.dao.ConsultationDao consultationDao) {
        this.statistiqueDao = statistiqueDao;
        this.boutiqueDao = boutiqueDao;
        this.offreDao = offreDao;
        this.consultationDao = consultationDao;
    }

    public ReleveVendeur releve(Utilisateur acteur, long boutiqueId, LocalDate du, LocalDate au) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        if (du == null || au == null) {
            throw new ValidationException("période", "Les dates de début et de fin sont obligatoires.");
        }
        if (du.isAfter(au)) {
            throw new ValidationException("période", "La date de début doit précéder la date de fin.");
        }
        if (ChronoUnit.DAYS.between(du, au) > JOURS_MAX) {
            throw new ValidationException("période", "La période ne peut pas dépasser un an.");
        }
        return Transactions.executer(conn -> {
            Boutique boutique = boutiquePropre(conn, acteur, boutiqueId);
            List<LigneReleve> lignes = statistiqueDao.lignesReleve(conn, boutiqueId, du.atStartOfDay(),
                    au.plusDays(1).atStartOfDay(), LIGNES_MAX);
            BigDecimal brut = BigDecimal.ZERO;
            BigDecimal commissions = BigDecimal.ZERO;
            BigDecimal net = BigDecimal.ZERO;
            for (LigneReleve l : lignes) {
                brut = brut.add(l.brut());
                commissions = commissions.add(l.commission());
                net = net.add(l.net());
            }
            return new ReleveVendeur(boutiqueId, boutique.getNom(), boutique.getCoordonneesReversement(), du, au,
                    brut, commissions, net, lignes);
        });
    }

    public TableauBordVendeur tableauBordVendeur(Utilisateur acteur, long boutiqueId) {
        Autorisation.exigerRole(acteur, Role.VENDEUR);
        return Transactions.executer(conn -> {
            boutiquePropre(conn, acteur, boutiqueId);
            LocalDateTime debutMois = LocalDate.now().withDayOfMonth(1).atStartOfDay();
            return new TableauBordVendeur(statistiqueDao.compterSousCommandesATraiter(conn, boutiqueId),
                    offreDao.trouverSousSeuil(conn, boutiqueId),
                    statistiqueDao.chiffreAffaires(conn, boutiqueId, debutMois), alertes(conn, boutiqueId));
        });
    }

    private com.placemarche.modele.AlerteExpiration alertes(Connection conn, long boutiqueId) throws SQLException {
        java.util.List<com.placemarche.modele.OffreProduit> expirees = new java.util.ArrayList<>();
        java.util.List<com.placemarche.modele.OffreProduit> bientot = new java.util.ArrayList<>();
        for (com.placemarche.modele.OffreProduit op : consultationDao.offresExpirant(conn, boutiqueId,
                LocalDate.now().plusDays(7))) {
            (op.offre().isExpiree() ? expirees : bientot).add(op);
        }
        return new com.placemarche.modele.AlerteExpiration(expirees, bientot);
    }

    public TableauBordAdmin tableauBordAdmin(Utilisateur acteur) {
        Autorisation.exigerRole(acteur, Role.ADMIN);
        return Transactions.executer(conn -> new TableauBordAdmin(statistiqueDao.compterBoutiquesEnAttente(conn),
                statistiqueDao.commissionsPercues(conn, null),
                statistiqueDao.commissionsPercues(conn, LocalDate.now().withDayOfMonth(1).atStartOfDay())));
    }

    private Boutique boutiquePropre(Connection conn, Utilisateur acteur, long boutiqueId) throws SQLException {
        Boutique boutique = boutiqueDao.trouverParId(conn, boutiqueId)
                .orElseThrow(() -> new ValidationException("Boutique introuvable."));
        if (boutique.getProprietaireId() != acteur.getId()) {
            throw new AccesRefuseException("Cette boutique ne vous appartient pas.");
        }
        return boutique;
    }
}
