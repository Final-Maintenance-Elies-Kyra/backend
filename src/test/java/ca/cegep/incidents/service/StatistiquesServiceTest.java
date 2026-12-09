package ca.cegep.incidents.service;

import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.model.Local;
import ca.cegep.incidents.model.Poste;
import ca.cegep.incidents.repository.IncidentRepository;
import ca.cegep.incidents.repository.LocalRepository;
import ca.cegep.incidents.repository.PosteRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

class StatistiquesServiceTest {

    private final IncidentRepository incidentRepository = mock(IncidentRepository.class);
    private final LocalRepository localRepository = mock(LocalRepository.class);
    private final PosteRepository posteRepository = mock(PosteRepository.class);
    private final StatistiquesService service =
            new StatistiquesService(incidentRepository, localRepository, posteRepository);

    @Test
    void calculer_retourneLesStatistiquesParLocalDureeEtPoste() {
        LocalDateTime debut = LocalDateTime.of(2026, 1, 1, 8, 0);
        when(localRepository.findAll()).thenReturn(List.of(
                new Local(1L, "S-021", "S"), new Local(2L, "S-028", "S")));
        when(posteRepository.findAll()).thenReturn(List.of(
                new Poste(1L, "Poste 1", "FONCTIONNEL", 1L),
                new Poste(2L, "Poste 2", "FONCTIONNEL", 2L)));
        when(localRepository.findById(1L)).thenReturn(java.util.Optional.of(new Local(1L, "S-021", "S")));
        when(incidentRepository.findAll()).thenReturn(List.of(
                new Incident(1L, "Ouvert", "HAUTE", "OUVERT", 1L, debut, null),
                new Incident(2L, "En cours", "BASSE", "EN_COURS", 1L, debut, null),
                new Incident(3L, "Résolu", "MOYENNE", "RESOLU", 2L, debut, debut.plusHours(2), null),
                new Incident(4L, "Fermé", "BASSE", "FERME", 2L, debut, debut.plusHours(4), null),
                new Incident(5L, "Autre ouvert", "BASSE", "OUVERT", 1L, debut, null)));

        StatistiquesService.Statistiques resultat = service.calculer();

        assertEquals(3, resultat.incidentsOuvertsParLocal().get(0).nombreIncidentsOuverts());
        assertEquals(0, resultat.incidentsOuvertsParLocal().get(1).nombreIncidentsOuverts());
        assertEquals(3.0, resultat.tempsMoyenResolutionHeures(), 0.001);
        assertEquals(3, resultat.postePlusSignale().nombreIncidents());
        assertEquals("Poste 1", resultat.postePlusSignale().numeroPoste());
    }

    @Test
    void calculer_sansIncidentResoluOuSignale_neRetournePasDeMoyenneNiPoste() {
        when(localRepository.findAll()).thenReturn(List.of(new Local(1L, "S-021", "S")));
        when(posteRepository.findAll()).thenReturn(List.of(new Poste(1L, "Poste 1", "FONCTIONNEL", 1L)));
        when(incidentRepository.findAll()).thenReturn(List.of());

        StatistiquesService.Statistiques resultat = service.calculer();

        assertNull(resultat.tempsMoyenResolutionHeures());
        assertNull(resultat.postePlusSignale());
        assertEquals(0, resultat.incidentsOuvertsParLocal().get(0).nombreIncidentsOuverts());
    }
}
