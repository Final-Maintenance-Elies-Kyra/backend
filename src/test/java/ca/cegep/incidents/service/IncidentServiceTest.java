package ca.cegep.incidents.service;

import ca.cegep.incidents.exception.RessourceIntrouvableException;
import ca.cegep.incidents.model.Poste;
import ca.cegep.incidents.repository.IncidentRepository;
import ca.cegep.incidents.repository.PosteRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import ca.cegep.incidents.model.Incident;
import org.mockito.InjectMocks;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;


/**
 * Squelettes de tests à compléter (voir ENONCE_PROJET.md).
 * Implémentez les 3 tests ci-dessous : 1 simple (sans mock), 1 sur une exception
 * (assertThrows), 1 avec mock (Mockito, vérifiez les interactions avec verify(...)).
 */
@ExtendWith(MockitoExtension.class)
class IncidentServiceTest {

    @Mock
    private IncidentRepository repository;

    @Mock
    private AssignationTechniciensService assignationTechniciensService;

    @Mock
    private PosteRepository posteRepository;

    @Test
    void calculerDelaiCibleHeures_prioriteHaute_estPlafonneA4Heures() {
        assertEquals(4, service.calculerDelaiCibleHeures("HAUTE", 10));
    }

    @Test
    void changerStatut_incidentDejaFerme_lanceIllegalStateException() {
        // Arrange : mock repository.findById(...) retournant un incident avec statut FERME
        Incident incident = new Incident(1L, "Ecran Noir", "HAUTE", "FERME", 3L,
                LocalDateTime.now(), "Technicienne Kyra");
        when(repository.findById(1L)).thenReturn(Optional.of(incident));
        // Act + Assert : assertThrows(IllegalStateException.class, () -> ...)
        // Vérifiez aussi que repository.save(...) n'est jamais appelé (verify(repository, never())...)
        assertThrows(IllegalStateException.class, () -> service.changerStatut(1L, "OUVERT"));
        verify(repository, never()).save(any());
    }

    @Test
    void creer_incidentValide_estSauvegardeParLeRepository() {
        when(posteRepository.findById(1L)).thenReturn(Optional.of(new Poste(1L, "Poste 1", "FONCTIONNEL", 1L)));
        when(assignationTechniciensService.trouverTechnicienDisponible())
                .thenReturn(java.util.Optional.of("Alice Martin"));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Incident incident = service.creer("Test", "HAUTE", 1L, null);

        assertEquals("Alice Martin", incident.getTechnicienAssigne());
        assertEquals("ASSIGNE", incident.getStatut());
        verify(repository).save(any(Incident.class));
    }

    @Test
    void creer_aucunTechnicienDisponible_resteOuvertSansAssignation() {
        when(posteRepository.findById(1L)).thenReturn(Optional.of(new Poste(1L, "Poste 1", "FONCTIONNEL", 1L)));
        when(assignationTechniciensService.trouverTechnicienDisponible())
                .thenReturn(java.util.Optional.empty());
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        Incident incident = service.creer("Test", "MOYENNE", 1L, null);

        assertEquals("OUVERT", incident.getStatut());
        assertNull(incident.getTechnicienAssigne());
        verify(repository).save(any(Incident.class));
    }

    @ParameterizedTest
    @ValueSource(strings = {"RESOLU", "FERME"})
    void assignerTechnicien_incidentTermine_lanceIllegalStateException(String statut) {
        // Arrange
        Incident incident = new Incident(2L, "Problème de clavier", "BASSE", statut, 1L,
                LocalDateTime.now(), null);
        when(repository.findById(2L)).thenReturn(Optional.of(incident));

        // Act + Assert
        assertThrows(IllegalStateException.class, () -> service.assignerTechnicien(2L, "Technicien A"));
        verify(repository, never()).save(any());
    }

    @Test
    void changerStatut_enregistreLaTransitionDansLHistorique() {
        // Arrange
        Incident incident = new Incident(1L, "Écran noir", "HAUTE", "OUVERT", 3L,
                LocalDateTime.now(), null);
        when(repository.findById(1L)).thenReturn(Optional.of(incident));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        service.changerStatut(1L, "EN_COURS");

        // Assert
        assertEquals("OUVERT", service.historique(1L).get(0).ancienStatut());
    }

    @Test
    void calculerDelaiCibleHeures_prioriteMoyenne_estPlafonneA24Heures() {
        assertEquals(24, service.calculerDelaiCibleHeures("MOYENNE", 30));
    }

    @Test
    void calculerDelaiCibleHeures_prioriteBasse_estLaMoitieDesHeures() {
        assertEquals(5, service.calculerDelaiCibleHeures("BASSE", 10));
    }

    @Test
    void assignerTechnicien_nomMalEcrit_estMisEnForme() {
        // Arrange
        Incident incident = new Incident(3L, "Souris brisée", "BASSE", "OUVERT", 1L,
                LocalDateTime.now(), null);
        when(repository.findById(3L)).thenReturn(Optional.of(incident));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Incident resultat = service.assignerTechnicien(3L, "  aLICE  ");

        // Assert
        assertEquals("Alice", resultat.getTechnicienAssigne());
    }

    @Test
    void assignerTechnicien_incidentEnCours_gardeLeStatutEnCours() {
        // Arrange
        Incident incident = new Incident(4L, "Imprimante bloquée", "MOYENNE", "EN_COURS", 1L,
                LocalDateTime.now(), null);
        when(repository.findById(4L)).thenReturn(Optional.of(incident));
        when(repository.save(any())).thenAnswer(invocation -> invocation.getArgument(0));

        // Act
        Incident resultat = service.assignerTechnicien(4L, "Bob");

        // Assert
        assertEquals("EN_COURS", resultat.getStatut());
    }

    @Test
    void creer_posteInexistant_lanceRessourceIntrouvableException() {
        // Arrange
        when(posteRepository.findById(999L)).thenReturn(Optional.empty());

        // Act + Assert
        assertThrows(RessourceIntrouvableException.class, () -> service.creer("Test", "HAUTE", 999L, null));
        verify(repository, never()).save(any());
    }

    @InjectMocks
    private IncidentService service;
}
