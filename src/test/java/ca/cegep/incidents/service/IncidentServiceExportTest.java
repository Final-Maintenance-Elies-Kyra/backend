package ca.cegep.incidents.service;

import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.repository.IncidentRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class IncidentServiceExportTest {

    @Mock
    private IncidentRepository repository;

    @InjectMocks
    private IncidentService service;

    @Test
    void exporterCsv_descriptionAvecVirgule_estEntreGuillemets() {
        // Arrange
        Incident incident = new Incident(1L, "Écran noir, souris morte", "HAUTE", "OUVERT", 3L,
                LocalDateTime.of(2026, 12, 4, 10, 0), "Technicien");
        when(repository.findAll()).thenReturn(List.of(incident));

        // Act
        String csv = service.exporterCsv();

        // Assert
        assertTrue(csv.contains("\"Écran noir, souris morte\""));
        verify(repository).findAll();
    }

    @Test
    void exporterCsv_sansTechnicien_colonneVide() {
        // Arrange
        Incident incident = new Incident(1L, "Souris", "BASSE", "OUVERT", 1L,
                LocalDateTime.of(2026, 12, 4, 10, 0), null);
        when(repository.findAll()).thenReturn(List.of(incident));

        // Act
        String csv = service.exporterCsv();

        // Assert (null pas affiché, colonne vide)
        assertFalse(csv.contains("null"));
    }
}