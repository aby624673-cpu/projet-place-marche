package com.placemarche.service;

import com.placemarche.dao.AdresseDaoJdbc;
import com.placemarche.dao.AttributProduitDaoJdbc;
import com.placemarche.dao.AvisDaoJdbc;
import com.placemarche.dao.BoutiqueDaoJdbc;
import com.placemarche.dao.CategorieDaoJdbc;
import com.placemarche.dao.CommandeDaoJdbc;
import com.placemarche.dao.CommissionDaoJdbc;
import com.placemarche.dao.ConsultationDaoJdbc;
import com.placemarche.dao.ExpeditionDaoJdbc;
import com.placemarche.dao.LigneCommandeDaoJdbc;
import com.placemarche.dao.MouvementStockDaoJdbc;
import com.placemarche.dao.OffreDaoJdbc;
import com.placemarche.dao.PaiementDaoJdbc;
import com.placemarche.dao.PanierDaoJdbc;
import com.placemarche.dao.ParametreDaoJdbc;
import com.placemarche.dao.ProduitDaoJdbc;
import com.placemarche.dao.RechercheDaoJdbc;
import com.placemarche.dao.SousCommandeDaoJdbc;
import com.placemarche.dao.StatistiqueDaoJdbc;
import com.placemarche.dao.UtilisateurDaoJdbc;

/** Racine de composition : assemble DAO et services une seule fois. L'interface n'utilise que ces services. */
public final class Services {

    public final UtilisateurService utilisateurs;
    public final AdresseService adresses;
    public final BoutiqueService boutiques;
    public final CategorieService categories;
    public final ProduitService produits;
    public final OffreService offres;
    public final StockService stocks;
    public final PanierService paniers;
    public final CommandeService commandes;
    public final PaiementService paiements;
    public final RechercheService recherche;
    public final ExpeditionService expeditions;
    public final AvisService avis;
    public final ParametrageService parametrage;
    public final ReleveService releves;
    public final ConsultationService consultation;
    public final ExpirationScheduler expiration;

    public Services(PasserellePaiement passerelle, Transporteur transporteur) {
        UtilisateurDaoJdbc utilisateurDao = new UtilisateurDaoJdbc();
        AdresseDaoJdbc adresseDao = new AdresseDaoJdbc();
        BoutiqueDaoJdbc boutiqueDao = new BoutiqueDaoJdbc();
        CategorieDaoJdbc categorieDao = new CategorieDaoJdbc();
        ProduitDaoJdbc produitDao = new ProduitDaoJdbc();
        AttributProduitDaoJdbc attributDao = new AttributProduitDaoJdbc();
        OffreDaoJdbc offreDao = new OffreDaoJdbc();
        MouvementStockDaoJdbc mouvementDao = new MouvementStockDaoJdbc();
        PanierDaoJdbc panierDao = new PanierDaoJdbc();
        CommandeDaoJdbc commandeDao = new CommandeDaoJdbc();
        SousCommandeDaoJdbc sousCommandeDao = new SousCommandeDaoJdbc();
        LigneCommandeDaoJdbc ligneCommandeDao = new LigneCommandeDaoJdbc();
        PaiementDaoJdbc paiementDao = new PaiementDaoJdbc();
        ExpeditionDaoJdbc expeditionDao = new ExpeditionDaoJdbc();
        ConsultationDaoJdbc consultationDao = new ConsultationDaoJdbc();

        utilisateurs = new UtilisateurService(utilisateurDao);
        adresses = new AdresseService(adresseDao);
        boutiques = new BoutiqueService(boutiqueDao, utilisateurDao);
        categories = new CategorieService(categorieDao);
        produits = new ProduitService(produitDao, attributDao, categorieDao);
        offres = new OffreService(offreDao, boutiqueDao, produitDao, mouvementDao);
        stocks = new StockService(offreDao, boutiqueDao, mouvementDao);
        paniers = new PanierService(panierDao, offreDao);
        paiements = new PaiementService(paiementDao, commandeDao, sousCommandeDao, ligneCommandeDao, stocks,
                passerelle);
        commandes = new CommandeService(commandeDao, sousCommandeDao, ligneCommandeDao, panierDao, adresseDao,
                offreDao, boutiqueDao, stocks, new CommissionService(new CommissionDaoJdbc()), paiements);
        recherche = new RechercheService(new RechercheDaoJdbc(), categorieDao, produitDao, attributDao);
        expeditions = new ExpeditionService(expeditionDao, sousCommandeDao, commandeDao, boutiqueDao,
                consultationDao, transporteur);
        avis = new AvisService(new AvisDaoJdbc());
        parametrage = new ParametrageService(new ParametreDaoJdbc(), boutiqueDao);
        releves = new ReleveService(new StatistiqueDaoJdbc(), boutiqueDao, offreDao, consultationDao);
        consultation = new ConsultationService(consultationDao, commandeDao, adresseDao, utilisateurDao, boutiqueDao,
                paiementDao, expeditionDao);
        expiration = new ExpirationScheduler(commandes);
    }

    /** Assemblage standard : passerelle et transporteur simulés. */
    public static Services standard() {
        return new Services(new PasserelleSimulee(), new TransporteurSimule());
    }
}
