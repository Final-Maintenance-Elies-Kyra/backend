package ca.cegep.incidents.service;

import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.repository.IncidentRepository;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AssignationTechniciensServiceTest {

    @Test
    void choisitTechnicienChargeMinimale_EgaliteAlphabétique() {
        IncidentRepository repository = new IncidentRepository();
        repository.save(new Incident(null, "Charge Bob", "HAUTE", "ASSIGNE", 1L,
                LocalDateTime.now(), "Bob Tremblay"));

        AssignationTechniciensService service = new AssignationTechniciensService(
                repository, "Bob Tremblay,Alice Martin");

        Optional<String> selection = service.trouverTechnicienDisponible();

        assertTrue(selection.isPresent());
        assertEquals("Alice Martin", selection.get());
    }

    @Test
    void aucunIncidentActifChoisitPremierOrdreAlphabetique() {
        IncidentRepository repository = new IncidentRepository();
        AssignationTechniciensService service = new AssignationTechniciensService(
                repository, "Chloe Roy,Alice Martin");

        assertEquals("Alice Martin", service.trouverTechnicienDisponible().orElseThrow());
    }

    @Test
    void aucuneListeDisponibleRetourneVide() {
        AssignationTechniciensService service = new AssignationTechniciensService(
                new IncidentRepository(), "");

        assertTrue(service.trouverTechnicienDisponible().isEmpty());
    }
}
