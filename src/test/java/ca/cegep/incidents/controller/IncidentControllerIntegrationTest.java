package ca.cegep.incidents.controller;

import org.junit.jupiter.api.Test;
import ca.cegep.incidents.exception.GestionnaireErreurs;
import ca.cegep.incidents.repository.IncidentRepository;
import ca.cegep.incidents.repository.PosteRepository;
import ca.cegep.incidents.service.AssignationTechniciensService;
import ca.cegep.incidents.service.IncidentService;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class IncidentControllerIntegrationTest {

    private MockMvc mockMvc;

    @BeforeEach
    void initialiser() {
        IncidentRepository repository = new IncidentRepository();
        AssignationTechniciensService assignation = new AssignationTechniciensService(
                repository, "Alice Martin,Bob Tremblay");
        IncidentService service = new IncidentService(repository, assignation, new PosteRepository());
        mockMvc = MockMvcBuilders.standaloneSetup(new IncidentController(service))
                .setControllerAdvice(new GestionnaireErreurs())
                .build();
    }

    @Test
    void creationIncidentEstAssigneeAutomatiquement() throws Exception {
        mockMvc.perform(post("/api/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Incident d'intégration",
                                  "priorite": "HAUTE",
                                  "posteId": 1
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.statut").value("ASSIGNE"))
                .andExpect(jsonPath("$.technicienAssigne").value("Alice Martin"));
    }

    @Test
    void creationSansPosteId_retourne400() throws Exception {
        mockMvc.perform(post("/api/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Sans poste",
                                  "priorite": "HAUTE"
                                }
                                """))
                .andExpect(status().isBadRequest());
    }

    @Test
    void creationAvecPosteInexistant_retourne404() throws Exception {
        mockMvc.perform(post("/api/incidents")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "description": "Poste fantôme",
                                  "priorite": "HAUTE",
                                  "posteId": 999
                                }
                                """))
                .andExpect(status().isNotFound());
    }

}
