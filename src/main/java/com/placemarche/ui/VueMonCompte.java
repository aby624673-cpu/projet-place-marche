package com.placemarche.ui;

import com.placemarche.modele.Role;
import com.placemarche.modele.Utilisateur;
import com.placemarche.service.Session;

import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridLayout;

/** Mon compte : modifier ses informations, son identifiant de connexion (e-mail) et son mot de passe. */
public class VueMonCompte extends Vue {

    private final JLabel identite = new JLabel(" ");

    // informations
    private final JTextField nom = new JTextField(22);
    private final JTextField telephone = new JTextField(22);
    private final Formulaire formInfos = new Formulaire();
    // identifiant
    private final JTextField nouvelEmail = new JTextField(22);
    private final JPasswordField mdpPourEmail = new JPasswordField(22);
    private final Formulaire formEmail = new Formulaire();
    // mot de passe
    private final JPasswordField mdpActuel = new JPasswordField(22);
    private final JPasswordField mdpNouveau = new JPasswordField(22);
    private final JPasswordField mdpConfirmation = new JPasswordField(22);
    private final Formulaire formMdp = new Formulaire();

    public VueMonCompte(FenetrePrincipale fenetre) {
        super(fenetre);
        add(Theme.titre("Mon compte"), BorderLayout.NORTH);

        identite.setFont(Theme.police(java.awt.Font.PLAIN, 14f));
        identite.setForeground(Theme.GRIS_TEXTE);

        formInfos.ajouter("Nom complet", nom);
        formInfos.ajouter("Téléphone", telephone);
        formInfos.ajouterLigne(Theme.boutonPrincipal("Enregistrer mes informations", this::enregistrerInfos));

        formEmail.ajouter("Nouvel e-mail", nouvelEmail);
        formEmail.ajouter("Mot de passe actuel", mdpPourEmail);
        formEmail.ajouterLigne(Theme.boutonPrincipal("Changer mon identifiant", this::changerEmail));

        formMdp.ajouter("Mot de passe actuel", mdpActuel);
        formMdp.ajouter("Nouveau mot de passe", mdpNouveau);
        formMdp.ajouter("Confirmation", mdpConfirmation);
        formMdp.ajouterLigne(Theme.boutonPrincipal("Changer mon mot de passe", this::changerMotDePasse));

        JPanel colonne = new JPanel();
        colonne.setOpaque(false);
        colonne.setLayout(new BoxLayout(colonne, BoxLayout.Y_AXIS));
        colonne.add(identite);
        colonne.add(javax.swing.Box.createVerticalStrut(10));
        JPanel grille = new JPanel(new GridLayout(1, 3, 14, 0));
        grille.setOpaque(false);
        grille.setAlignmentX(Component.LEFT_ALIGNMENT);
        grille.add(carte("Mes informations", formInfos,
                "Nom et téléphone affichés sur vos commandes et vos factures."));
        grille.add(carte("Mon identifiant de connexion", formEmail,
                "Votre identifiant est votre adresse e-mail. Le mot de passe est redemandé pour confirmer."));
        grille.add(carte("Mon mot de passe", formMdp,
                "8 caractères minimum, avec au moins une lettre et un chiffre."));
        colonne.add(grille);
        identite.setAlignmentX(Component.LEFT_ALIGNMENT);
        JScrollPane defilement = new JScrollPane(colonne);
        defilement.setBorder(BorderFactory.createEmptyBorder());
        add(defilement, BorderLayout.CENTER);
    }

    private JPanel carte(String titre, Formulaire f, String aide) {
        JPanel c = Theme.carteBlanche(14);
        c.setLayout(new BorderLayout(0, 8));
        JPanel haut = new JPanel(new BorderLayout(0, 4));
        haut.setOpaque(false);
        haut.add(Theme.sousTitre(titre), BorderLayout.NORTH);
        JLabel a = new JLabel("<html>" + aide + "</html>");
        a.setForeground(Theme.GRIS_TEXTE);
        haut.add(a, BorderLayout.CENTER);
        c.add(haut, BorderLayout.NORTH);
        JPanel milieu = new JPanel(new BorderLayout());
        milieu.setOpaque(false);
        milieu.add(f, BorderLayout.NORTH);
        c.add(milieu, BorderLayout.CENTER);
        return c;
    }

    @Override
    public void actualiser() {
        Utilisateur u = moi();
        if (u == null) {
            return;
        }
        String role = u.getRole() == Role.ADMIN ? "administrateur" : u.getRole() == Role.VENDEUR ? "vendeur" : "client";
        identite.setText("Connecté en tant que " + u.getEmail() + "  ·  " + role);
        nom.setText(u.getNom());
        telephone.setText(u.getTelephone() == null ? "" : u.getTelephone());
        for (JPasswordField p : new JPasswordField[]{mdpPourEmail, mdpActuel, mdpNouveau, mdpConfirmation}) {
            p.setText("");
        }
        nouvelEmail.setText("");
        formInfos.effacerErreurs();
        formEmail.effacerErreurs();
        formMdp.effacerErreurs();
    }

    private void appliquer(Utilisateur frais, String message) {
        Session.ouvrir(frais);
        fenetre.actualiserUtilisateur(frais);
        actualiser();
        Messages.info(this, message);
    }

    private void enregistrerInfos() {
        formInfos.effacerErreurs();
        Taches.lancer(this, () -> services().utilisateurs.modifierProfil(moi(), nom.getText(), telephone.getText()),
                u -> appliquer(u, "Vos informations ont été enregistrées."), erreur -> formInfos.signaler(this, erreur));
    }

    private void changerEmail() {
        formEmail.effacerErreurs();
        String mdp = new String(mdpPourEmail.getPassword());
        Taches.lancer(this, () -> services().utilisateurs.changerEmail(moi(), mdp, nouvelEmail.getText()),
                u -> appliquer(u, "Votre identifiant de connexion est maintenant : " + u.getEmail()
                        + "\nUtilisez-le à votre prochaine connexion."), erreur -> formEmail.signaler(this, erreur));
    }

    private void changerMotDePasse() {
        formMdp.effacerErreurs();
        String nouveau = new String(mdpNouveau.getPassword());
        if (!nouveau.equals(new String(mdpConfirmation.getPassword()))) {
            formMdp.erreurSur("Confirmation", "Les deux mots de passe sont différents.");
            return;
        }
        String actuel = new String(mdpActuel.getPassword());
        Taches.lancer(this, () -> services().utilisateurs.changerMotDePasse(moi(), actuel, nouveau),
                u -> appliquer(u, "Votre mot de passe a été changé."), erreur -> formMdp.signaler(this, erreur));
    }
}
