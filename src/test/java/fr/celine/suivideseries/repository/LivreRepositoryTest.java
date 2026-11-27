package fr.celine.suivideseries.repository;

import fr.celine.suivideseries.dto.AuteursSeriesEnCoursDTO;
import fr.celine.suivideseries.dto.NombreParAnneeDTO;
import fr.celine.suivideseries.entity.Livre;
import fr.celine.suivideseries.entity.Serie;
import fr.celine.suivideseries.entity.Utilisateur;
import fr.celine.suivideseries.enums.FormatLivre;
import fr.celine.suivideseries.enums.StatutLivre;
import fr.celine.suivideseries.enums.StatutPublication;
import fr.celine.suivideseries.enums.StatutSerie;
import jakarta.transaction.Transactional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

import java.time.LocalDate;
import java.time.Month;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.AssertionsForClassTypes.tuple;


@Transactional
@DataJpaTest
class LivreRepositoryTest {

    @Autowired
    private LivreRepository livreRepository;

    @Autowired
    private TestEntityManager entityManager;
    private Livre livre;
    private Utilisateur utilisateur;
    private Utilisateur autreUtilisateur;
    private Serie serie;

    @BeforeEach
    void setup(){
        utilisateur = new Utilisateur("Waucheul", "Céline", "Kitsune", "monemail@email.fr");
        utilisateur.setMdp("Azerty123");
        autreUtilisateur = new Utilisateur("Waucheul", "Céline", "Amaterasu", "autreemail@email.fr");
        autreUtilisateur.setMdp("Azerty123");
        serie = new Serie("Le puits des mémoires", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 3);
        livre = new Livre("Gabriel Katz", "La traque", "1234567891234", 1, StatutLivre.LU, FormatLivre.PAPIER, null, null, serie);

        entityManager.persist(utilisateur);
        entityManager.persist(autreUtilisateur);
        entityManager.persist(serie);
        entityManager.persist(livre);
        entityManager.flush();
    }

    @Test
    @DisplayName("Doit retourner le livre par un isbn donné")
    void findByIsbn_ReturnLivre(){
        Optional<Livre> resultat = livreRepository.findByIsbn("1234567891234");

        assertThat(resultat).isPresent();
        assertThat(resultat.get().getIsbn()).isEqualTo("1234567891234");
    }

    @Test
    @DisplayName("Doit retourner le livre en fonction de son numéro dans la série")
    void findByNumeroDansLaSerie_ReturnLivre(){
        Optional<Livre> resultat = livreRepository.findByNumeroDansLaSerieAndSerie(1, serie);

        assertThat(resultat).isPresent();
        assertThat(resultat.get().getNumeroDansLaSerie()).isEqualTo(1);
    }

    @Test
    @DisplayName("Doit retourner la liste des auteurs triée par ordre alphabétique, sans doublon")
    void trouverAuteurParOrdreAlphabetique_returnAuteursTriesSansDoublon(){
        // Deuxième livre du même auteur (pour vérifier le DISTINCT) + un auteur qui doit passer avant dans le tri
        Livre livre2 = new Livre("Gabriel Katz", "Le fils de la lune", "9876543219876", 2, StatutLivre.DANS_PAL, FormatLivre.PAPIER, null,
                null,serie);
        Livre livre3 = new Livre("Alison Germain", "Le Souffle de Midas", "1111111111111", 1, StatutLivre.LU, FormatLivre.EBOOK, null, null,
                serie);

        // Auteur chez autreUtilisateur qui s'intercalerait entre Alison et Gabriel si le filtre ne marchait pas
        Serie serieAutreUtilisateur = new Serie("Riyria", autreUtilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 1);
        Livre livreAutreUtilisateur = new Livre("Christelle Dabos", "Les fiancés de l'hiver", "2222222222222", 1, StatutLivre.LU, FormatLivre.EBOOK,
                null, null, serieAutreUtilisateur);

        entityManager.persist(livre2);
        entityManager.persist(livre3);
        entityManager.persist(serieAutreUtilisateur);
        entityManager.persist(livreAutreUtilisateur);
        entityManager.flush();

        List<String> resultat = livreRepository.trouverAuteurParOrdreAlphabetique(utilisateur);

        assertThat(resultat).isNotNull().containsExactly("Alison Germain", "Gabriel Katz");
    }

    @Test
    @DisplayName("Doit compter les livres selon leur statut et leur format")
    void countByStatutLivreAndFormatLivre_returnsBonCompte(){
        Livre livre2 = new Livre("Gabriel Katz", "Le fils de la lune", "9876543219876", 2, StatutLivre.LU, FormatLivre.EBOOK, null, null,serie);
        Livre livre3 = new Livre("Gabriel Katz", "La traque 3", "9876543219877", 3, StatutLivre.LU, FormatLivre.EBOOK, null, null, serie);

        // Livre identique (statut/format) chez autreUtilisateur : ne doit pas être compté
        Serie serieAutreUtilisateur = new Serie("Riyria", autreUtilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 1);
        Livre livreAutreUtilisateur = new Livre("Michael J. Sullivan", "Tome 1", "1111111111111", 1, StatutLivre.LU, FormatLivre.EBOOK, null, null,
                serieAutreUtilisateur);

        entityManager.persist(livre2);
        entityManager.persist(livre3);
        entityManager.persist(serieAutreUtilisateur);
        entityManager.persist(livreAutreUtilisateur);
        entityManager.flush();

        long resultat = livreRepository.countByStatutLivreAndFormatLivreAndSerieUtilisateur(StatutLivre.LU, FormatLivre.EBOOK, utilisateur);

        assertThat(resultat).isEqualTo(2);
    }

    @Test
    @DisplayName("Doit retourner les auteurs triés par nombre de séries en cours décroissant, puis par ordre alphabétique")
    void trouverAuteursParNombreSerieEnCours_returnAuteursTriesParNombreDecroissant(){
        // "Gabriel Katz" a déjà 1 série EN_COURS via le setup (livre + serie).
        // On lui ajoute une deuxième série EN_COURS pour qu'il passe devant "Alison Germain".
        Serie serieBis = new Serie("Le fils de la lune", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 1);
        Livre livreGabrielBis = new Livre("Gabriel Katz", "Tome unique", "9999999999999", 1, StatutLivre.LU, FormatLivre.PAPIER, null, null,
                serieBis);

        Serie serieAlison = new Serie("Le Souffle de Midas", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 1);
        Livre livreAlison = new Livre("Alison Germain", "Tome 1", "8888888888888", 1, StatutLivre.LU, FormatLivre.EBOOK, null, null, serieAlison);

        // Auteur chez autreUtilisateur avec 3 séries EN_COURS : passerait en tête si le filtre ne marchait pas
        Serie serieAutreUtilisateur1 = new Serie("Riyria", autreUtilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 1);
        Livre livreAutreUtilisateur1 = new Livre("Michael J. Sullivan", "Tome 1", "1111111111111", 1, StatutLivre.LU, FormatLivre.EBOOK, null, null,
                serieAutreUtilisateur1);
        Serie serieAutreUtilisateur2 = new Serie("Les Royaumes disparus", autreUtilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 1);
        Livre livreAutreUtilisateur2 = new Livre("Michael J. Sullivan", "Tome 1", "2222222222222", 1, StatutLivre.LU, FormatLivre.EBOOK, null, null,
                serieAutreUtilisateur2);
        Serie serieAutreUtilisateur3 = new Serie("Legends of the First Empire", autreUtilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 1);
        Livre livreAutreUtilisateur3 = new Livre("Michael J. Sullivan", "Tome 1", "3333333333333", 1, StatutLivre.LU, FormatLivre.EBOOK, null, null,
                serieAutreUtilisateur3);

        entityManager.persist(serieBis);
        entityManager.persist(livreGabrielBis);
        entityManager.persist(serieAlison);
        entityManager.persist(livreAlison);
        entityManager.persist(serieAutreUtilisateur1);
        entityManager.persist(livreAutreUtilisateur1);
        entityManager.persist(serieAutreUtilisateur2);
        entityManager.persist(livreAutreUtilisateur2);
        entityManager.persist(serieAutreUtilisateur3);
        entityManager.persist(livreAutreUtilisateur3);
        entityManager.flush();

        Pageable pageable = PageRequest.of(0, 5);
        List<AuteursSeriesEnCoursDTO> resultat = livreRepository.trouverAuteursParNombreSerieEnCours(utilisateur, pageable);

        assertThat(resultat).isNotNull().hasSize(2);
        assertThat(resultat.get(0).getAuteur()).isEqualTo("Gabriel Katz");
        assertThat(resultat.get(0).getNombreSeries()).isEqualTo(2);
        assertThat(resultat.get(1).getAuteur()).isEqualTo("Alison Germain");
        assertThat(resultat.get(1).getNombreSeries()).isEqualTo(1);
    }

    @Test
    @DisplayName("Ne doit pas compter une série qui n'est pas EN_COURS")
    void trouverAuteursParNombreSerieEnCours_excludesSerieNonEnCours(){
        // Deuxième série du même auteur mais TERMINEE : ne doit pas augmenter son compte.
        Serie serieTerminee = new Serie("Le fils de la lune", utilisateur, StatutSerie.TERMINEE, StatutPublication.TERMINEE, 1);
        Livre livreTermine = new Livre("Gabriel Katz", "Tome unique", "9999999999999", 1, StatutLivre.LU, FormatLivre.PAPIER, null, null,
                serieTerminee);

        entityManager.persist(serieTerminee);
        entityManager.persist(livreTermine);
        entityManager.flush();

        Pageable pageable = PageRequest.of(0, 5);
        List<AuteursSeriesEnCoursDTO> resultat = livreRepository.trouverAuteursParNombreSerieEnCours(utilisateur, pageable);

        assertThat(resultat).hasSize(1);
        assertThat(resultat.getFirst().getAuteur()).isEqualTo("Gabriel Katz");
        assertThat(resultat.getFirst().getNombreSeries()).isEqualTo(1);
    }

    @Test
    @DisplayName("Doit respecter la limite imposée par le Pageable")
    void trouverAuteursParNombreSerieEnCours_respectePageableLimit(){
        Serie serieAlison = new Serie("Le Souffle de Midas", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 1);
        Livre livreAlison = new Livre("Alison Germain", "Tome 1", "8888888888888", 1, StatutLivre.LU, FormatLivre.EBOOK, null, null, serieAlison);

        entityManager.persist(serieAlison);
        entityManager.persist(livreAlison);
        entityManager.flush();

        Pageable pageable = PageRequest.of(0, 1);
        List<AuteursSeriesEnCoursDTO> resultat = livreRepository.trouverAuteursParNombreSerieEnCours(utilisateur, pageable);

        assertThat(resultat).hasSize(1);
    }

    @Test
    @DisplayName("Doit compter les livres tome 1 lus et série finie dans la même période")
    void compterSeriesCommenceesEtFiniesMemeAnnee_livreEtSerieDansLaPeriode_returnsUn(){
        Serie serieCommenceeEtFinie = new Serie("Alpha & Omega", utilisateur, StatutSerie.TERMINEE, StatutPublication.TERMINEE, 1);
        serieCommenceeEtFinie.setDateFin(LocalDate.of(2026, Month.JUNE, 15));
        Livre tome1 = new Livre("Patricia Briggs", "Tome 1", "1111111111111", 1, StatutLivre.LU, FormatLivre.EBOOK, null,
                LocalDate.of(2026, Month.MARCH, 1), serieCommenceeEtFinie);

        // Même scénario chez autreUtilisateur : ne doit pas être compté
        Serie serieAutreUtilisateur = new Serie("Riyria", autreUtilisateur, StatutSerie.TERMINEE, StatutPublication.TERMINEE, 1);
        serieAutreUtilisateur.setDateFin(LocalDate.of(2026, Month.JUNE, 15));
        Livre tome1AutreUtilisateur = new Livre("Michael J. Sullivan", "Tome 1", "2222222222222", 1, StatutLivre.LU, FormatLivre.EBOOK, null,
                LocalDate.of(2026, Month.MARCH, 1), serieAutreUtilisateur);

        entityManager.persist(serieCommenceeEtFinie);
        entityManager.persist(tome1);
        entityManager.persist(serieAutreUtilisateur);
        entityManager.persist(tome1AutreUtilisateur);
        entityManager.flush();

        long resultat = livreRepository.compterSeriesCommenceesEtFiniesMemeAnnee(LocalDate.of(2026, Month.JANUARY, 1), LocalDate.of(2026, Month.DECEMBER, 31), utilisateur);

        assertThat(resultat).isEqualTo(1);
    }

    @Test
    @DisplayName("Ne doit pas compter une série finie dans la période mais commencée une autre année")
    void compterSeriesCommenceesEtFiniesMemeAnnee_commenceeAvant_excludesSerie(){
        Serie serieCommenceeAvant = new Serie("Alpha & Omega", utilisateur, StatutSerie.TERMINEE, StatutPublication.TERMINEE, 1);
        serieCommenceeAvant.setDateFin(LocalDate.of(2026, Month.JUNE, 15));
        Livre tome1 = new Livre("Patricia Briggs", "Tome 1", "1111111111111", 1, StatutLivre.LU, FormatLivre.EBOOK, null,
                LocalDate.of(2022, Month.MARCH, 1), serieCommenceeAvant);

        entityManager.persist(serieCommenceeAvant);
        entityManager.persist(tome1);
        entityManager.flush();

        long resultat = livreRepository.compterSeriesCommenceesEtFiniesMemeAnnee(LocalDate.of(2026, Month.JANUARY, 1), LocalDate.of(2026, Month.DECEMBER, 31), utilisateur);

        assertThat(resultat).isZero();
    }

    @Test
    @DisplayName("Ne doit pas compter une série commencée dans la période mais pas encore finie")
    void compterSeriesCommenceesEtFiniesMemeAnnee_pasEncoreFinie_excludesSerie(){
        Serie serieEnCours = new Serie("Alpha & Omega", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 3);
        Livre tome1 = new Livre("Patricia Briggs", "Tome 1", "1111111111111", 1, StatutLivre.LU, FormatLivre.EBOOK, null,
                LocalDate.of(2026, Month.MARCH, 1), serieEnCours);

        entityManager.persist(serieEnCours);
        entityManager.persist(tome1);
        entityManager.flush();

        long resultat = livreRepository.compterSeriesCommenceesEtFiniesMemeAnnee(LocalDate.of(2026, Month.JANUARY, 1), LocalDate.of(2026, Month.DECEMBER, 31), utilisateur);

        assertThat(resultat).isZero();
    }

    @Test
    @DisplayName("Doit compter les livres par année en excluant les non lu et les dates de lecture absentes")
    void compterLivresParAnnee_donneesVariees_returnsRepartitionCorrecte(){
        Serie serie1 = new Serie("Cosmere", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 20);
        Serie serieAutreUtilisateur = new Serie("Kushiel", autreUtilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 9);
        Livre livreA = new Livre("Brandon Sanderson", "L'Empire ultime", "1111111111111", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.APRIL, 5), serie1);
        Livre livreB = new Livre("Brandon Sanderson", "Le Puits de l'ascension", "2222222222222", 2, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.MAY, 5), serie1);
        Livre livreC = new Livre("Brandon Sanderson", "Elantris", "3333333333333", 4, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2024, Month.APRIL, 22), serie1);
        Livre livreD = new Livre("Brandon Sanderson", "Le Héros des siècles", "4444444444444", 3, StatutLivre.DANS_PAL, FormatLivre.PAPIER, null, null, serie1);
        Livre livreE = new Livre("Brandon Sanderson", "Warbreaker", "5555555555555", 6, StatutLivre.LU, FormatLivre.PAPIER, null, null, serie1);
        Livre livreF = new Livre("Jacqueline Carey", "La Marque", "6666666666666", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.APRIL, 5), serieAutreUtilisateur);

        entityManager.persist(serie1);
        entityManager.persist(serieAutreUtilisateur);
        entityManager.persist(livreA);
        entityManager.persist(livreB);
        entityManager.persist(livreC);
        entityManager.persist(livreD);
        entityManager.persist(livreE);
        entityManager.persist(livreF);
        entityManager.flush();

        List<NombreParAnneeDTO> resultat = livreRepository.compterLivresParAnnee(utilisateur);

        assertThat(resultat)
                .extracting(NombreParAnneeDTO::getAnnee, NombreParAnneeDTO::getNombre)
                .containsExactly(
                        tuple(2025, 2L),
                        tuple(2024, 1L)
                );
    }

    @Test
    @DisplayName("Doit compter les séries commencées par année en excluant les cas limites")
    void compterSeriesCommenceesParAnnee_donneesVariees_returnsRepartitionCorrecte() {
        Serie serie1 = new Serie("Cosmere", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 20);
        Livre livreA = new Livre("Brandon Sanderson", "L'Empire ultime", "1111111111111", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.APRIL, 5), serie1);
        Livre livreB = new Livre("Brandon Sanderson", "Le Puits de l'ascension", "2222222222222", 2, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.MAY, 5), serie1);
        Serie serie2 = new Serie("Rebecca Kean", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 7);
        Livre livreC = new Livre("Cassandra O'Donnell", "Traquée", "3333333333333", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.APRIL, 5), serie2);
        Serie serie3 = new Serie("Le Porteur de lumière", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 5);
        Livre livreD = new Livre("Brett Weeks", "Le Prisme noir", "4444444444444", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2024, Month.APRIL, 5), serie3);
        Serie serie4 = new Serie("Hunger Game", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 3);
        Livre livreE = new Livre("Suzanne Collins", "Hunger Game", "5555555555555", 1, StatutLivre.DANS_PAL, FormatLivre.PAPIER, null, null, serie4);
        Serie serie5 = new Serie("Warcraft", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 20);
        Livre livreF = new Livre("Richard A. Knaark", "L'Aube des aspects", "6666666666666", 1, StatutLivre.LU, FormatLivre.PAPIER, null, null, serie5);
        Serie serie6 = new Serie("Kushiel", autreUtilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 9);
        Livre livreG = new Livre("Jacqueline Carey", "La Marque", "7777777777777", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.APRIL, 5), serie6);

        entityManager.persist(livreA);
        entityManager.persist(livreB);
        entityManager.persist(livreC);
        entityManager.persist(livreD);
        entityManager.persist(livreE);
        entityManager.persist(livreF);
        entityManager.persist(livreG);
        entityManager.persist(serie1);
        entityManager.persist(serie2);
        entityManager.persist(serie3);
        entityManager.persist(serie4);
        entityManager.persist(serie5);
        entityManager.persist(serie6);
        entityManager.flush();

        List<NombreParAnneeDTO> resultat = livreRepository.compterSeriesCommenceesParAnnee(utilisateur);

        assertThat(resultat)
                .extracting(NombreParAnneeDTO::getAnnee, NombreParAnneeDTO::getNombre)
                .containsExactly(
                        tuple(2025, 2L),
                        tuple(2024, 1L)
                );
    }

    @Test
    @DisplayName("Doit compter les séries commencées et finies par année en excluant les cas limites")
    void compterSeriesCommenceesEtFiniesParAnnee_donneesVariees_returnsRepartitionCorrecte(){
        Serie serie1 = new Serie("Cosmere", utilisateur, StatutSerie.TERMINEE, StatutPublication.TERMINEE, 20);
        serie1.setDateFin(LocalDate.of(2025, Month.DECEMBER, 5));
        Livre livreA = new Livre("Brandon Sanderson", "L'Empire ultime", "1111111111111", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.APRIL, 5), serie1);
        Livre livreB = new Livre("Brandon Sanderson", "Le Puits de l'ascension", "2222222222222", 2, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.MAY, 5), serie1);
        Serie serie2 = new Serie("Rebecca Kean", utilisateur, StatutSerie.TERMINEE, StatutPublication.TERMINEE, 7);
        serie2.setDateFin(LocalDate.of(2025, Month.DECEMBER, 5));
        Livre livreC = new Livre("Cassandra O'Donnell", "Traquée", "3333333333333", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2024, Month.APRIL, 5), serie2);
        Serie serie3 = new Serie("Le Porteur de lumière", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 5);
        Livre livreD = new Livre("Brett Weeks", "Le Prisme noir", "4444444444444", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.APRIL, 5), serie3);
        Serie serie4 = new Serie("Hunger Game", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 3);
        serie4.setDateFin(LocalDate.of(2025, Month.DECEMBER, 5));
        Livre livreE = new Livre("Suzanne Collins", "Hunger Games", "5555555555555", 1, StatutLivre.DANS_PAL, FormatLivre.PAPIER, null, null, serie4);
        Serie serie5 = new Serie("Warcraft", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 20);
        serie5.setDateFin(LocalDate.of(2024, Month.DECEMBER, 5));
        Livre livreF = new Livre("Richard A. Knaark", "L'Aube des aspects", "6666666666666", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2024, Month.AUGUST, 2), serie5);
        Serie serie6 = new Serie("Kushiel", autreUtilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 9);
        serie6.setDateFin(LocalDate.of(2025, Month.DECEMBER, 5));
        Livre livreG = new Livre("Jacqueline Carey", "La Marque", "7777777777777", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.APRIL, 5), serie6);

        entityManager.persist(livreA);
        entityManager.persist(livreB);
        entityManager.persist(livreC);
        entityManager.persist(livreD);
        entityManager.persist(livreE);
        entityManager.persist(livreF);
        entityManager.persist(livreG);
        entityManager.persist(serie1);
        entityManager.persist(serie2);
        entityManager.persist(serie3);
        entityManager.persist(serie4);
        entityManager.persist(serie5);
        entityManager.persist(serie6);
        entityManager.flush();

        List<NombreParAnneeDTO> resultat = livreRepository.compterSerieCommenceesEtFiniesParAnnee(utilisateur);

        assertThat(resultat)
                .extracting(NombreParAnneeDTO::getAnnee, NombreParAnneeDTO::getNombre)
                .containsExactly(
                        tuple(2025, 1L),
                        tuple(2024, 1L)
                );
    }

    @Test
    @DisplayName("Doit compter les séries avec seul le tome un lu par année en excluant les cas limites")
    void compterSeriesSeulTomeUnLuParAnnee_donneesVariees_returnsRepartitionCorrecte(){
        Serie serie1 = new Serie("Cosmere", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 20);
        Livre livreA = new Livre("Brandon Sanderson", "L'Empire ultime", "1111111111111", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2024, Month.APRIL, 5), serie1);
        Livre livreB = new Livre("Brandon Sanderson", "Le Puits de l'ascension", "2222222222222", 2, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.MAY, 5), serie1);
        Livre livreF = new Livre("Brandon Sanderson", "Le Héros des siècles", "6666666666666", 3, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2026, Month.DECEMBER, 5), serie1);
        Serie serie2 = new Serie("Rebecca Kean", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 7);
        Livre livreC = new Livre("Cassandra O'Donnell", "Traquée", "3333333333333", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.APRIL, 5), serie2);
        Livre livreH = new Livre("Cassandra O'Donnell", "Pacte de sang", "8888888888888", 2, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.MAY, 5), serie2);
        Serie serie3 = new Serie("Le Porteur de lumière", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 5);
        Livre livreD = new Livre("Brett Weeks", "Le Prisme noir", "4444444444444", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.APRIL, 5), serie3);
        Serie serie4 = new Serie("Hunger Game", utilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 3);
        Livre livreE = new Livre("Suzanne Collins", "Hunger Game", "5555555555555", 1, StatutLivre.DANS_PAL, FormatLivre.PAPIER, null, null, serie4);
        Livre livreI = new Livre("Suzanne Collins", "L'embrasement", "9999999999999", 2, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2025, Month.MAY, 5), serie4);
        Serie serie5 = new Serie("Kushiel", autreUtilisateur, StatutSerie.EN_COURS, StatutPublication.TERMINEE, 9);
        Livre livreG = new Livre("Jacqueline Carey", "La Marque", "7777777777777", 1, StatutLivre.LU, FormatLivre.PAPIER, null, LocalDate.of(2024, Month.APRIL, 5), serie5);

        entityManager.persist(serie1);
        entityManager.persist(serie2);
        entityManager.persist(serie3);
        entityManager.persist(serie4);
        entityManager.persist(serie5);
        entityManager.persist(livreA);
        entityManager.persist(livreB);
        entityManager.persist(livreC);
        entityManager.persist(livreD);
        entityManager.persist(livreE);
        entityManager.persist(livreF);
        entityManager.persist(livreG);
        entityManager.persist(livreH);
        entityManager.persist(livreI);
        entityManager.flush();

        List<NombreParAnneeDTO> resultat = livreRepository.compterSeriesAvecSeulTomeUnParAnnee(utilisateur);

        assertThat(resultat)
                .extracting(NombreParAnneeDTO::getAnnee, NombreParAnneeDTO::getNombre)
                .containsExactly(
                        tuple(2025, 1L),
                        tuple(2024, 1L)
                );
    }
}