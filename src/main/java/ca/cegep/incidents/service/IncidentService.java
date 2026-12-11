package ca.cegep.incidents.service;

import ca.cegep.incidents.exception.RessourceIntrouvableException;
import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.repository.IncidentRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import ca.cegep.incidents.model.ChangementStatut;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;

/** Logique métier des incidents. */
@Service
public class IncidentService {

    private final IncidentRepository repository;
    private final AssignationTechniciensService assignationTechniciensService;
    private final Map<Long, List<ChangementStatut>> historiques = new HashMap<>();

    public IncidentService(IncidentRepository repository,
            AssignationTechniciensService assignationTechniciensService) {
        this.repository = repository;
        this.assignationTechniciensService = assignationTechniciensService;
    }

    private void enregistrerChangement(Long id, String ancienStatut, String nouveauStatut) {
        historiques.computeIfAbsent(id, cle -> new ArrayList<>())
                .add(new ChangementStatut(ancienStatut, nouveauStatut, LocalDateTime.now()));
    }

    public List<Incident> lister() {
        return repository.findAll();
    }

    public Incident trouver(Long id) {
        return repository.findById(id).orElseThrow(() -> new RessourceIntrouvableException("Incident", id));
    }

    // NOTE (bogue connu, à corriger) : posteId n'est jamais validé ici contre PosteRepository.
    // Un incident peut donc être créé avec un posteId qui ne correspond à aucun poste existant.
    public Incident creer(String description, String priorite, Long posteId, String technicienAssigne) {
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("La description est obligatoire");
        }
        if (priorite == null || priorite.isBlank()) {
            throw new IllegalArgumentException("La priorité est obligatoire");
        }
        if (posteId == null) {
            throw new IllegalArgumentException("Le posteId est obligatoire");
        }
        String technicienAuto = assignationTechniciensService.trouverTechnicienDisponible().orElse(null);
        String statut = technicienAuto == null ? "OUVERT" : "ASSIGNE";
        Incident incident = new Incident(null, description, priorite, statut, posteId,
                LocalDateTime.now(), technicienAuto);
        return repository.save(incident);
    }

    public Incident modifier(Long id, String description, String priorite, Long posteId, String technicienAssigne) {
        Incident incident = trouver(id);
        if (description == null || description.isBlank()) {
            throw new IllegalArgumentException("La description est obligatoire");
        }
        if (priorite == null || priorite.isBlank()) {
            throw new IllegalArgumentException("La priorité est obligatoire");
        }
        if (posteId == null) {
            throw new IllegalArgumentException("Le posteId est obligatoire");
        }
        incident.setDescription(description);
        incident.setPriorite(priorite);
        incident.setPosteId(posteId);
        incident.setTechnicienAssigne(technicienAssigne);
        return repository.save(incident);
    }

    public void supprimer(Long id) {
        trouver(id);
        repository.deleteById(id);
    }

    public Incident changerStatut(Long id, String nouveauStatut) {
        Incident incident = trouver(id);
        // Vérification du statut actuel de l'incident avant de changer le statut
        if ("FERME".equals(incident.getStatut())) {
            throw new IllegalStateException("Impossible de changer le statut d'un incident déjà fermé");
        }
        enregistrerChangement(id, incident.getStatut(), nouveauStatut);
        incident.setStatut(nouveauStatut);
        if ("RESOLU".equals(nouveauStatut) || "FERME".equals(nouveauStatut)) {
            if (incident.getDateResolution() == null) {
                incident.setDateResolution(LocalDateTime.now());
            }
        } else {
            incident.setDateResolution(null);
        }
        return repository.save(incident);
    }

    /**
     * Assigne un technicien à un incident et met à jour son statut.
     * Code smell volontaire (semaine 6) : Long Method — cette méthode mélange validation,
     * mise en forme du nom, journalisation et transition de statut, au lieu de déléguer
     * chacune de ces responsabilités à une méthode dédiée.
     */
    public Incident assignerTechnicien(Long id, String technicien) {
        Incident incident = trouver(id);

        if ("RESOLU".equals(incident.getStatut()) || "FERME".equals(incident.getStatut())) {
            throw new IllegalStateException("Impossible d'assigner un technicien à un incident déjà résolu ou fermé");
        }

        if (technicien == null || technicien.isBlank()) {
            throw new IllegalArgumentException("Le nom du technicien est obligatoire");
        }

        String nomNettoye = technicien.trim();
        StringBuilder nomMisEnForme = new StringBuilder();
        for (int i = 0; i < nomNettoye.length(); i++) {
            char caractere = nomNettoye.charAt(i);
            if (i == 0) {
                nomMisEnForme.append(Character.toUpperCase(caractere));
            } else {
                nomMisEnForme.append(Character.toLowerCase(caractere));
            }
        }

        incident.setTechnicienAssigne(nomMisEnForme.toString());

        String ancienStatut = incident.getStatut();
        if (incident.getStatut().equals("OUVERT")) {
            incident.setStatut("ASSIGNE");
        } else if (incident.getStatut().equals("ASSIGNE")) {
            incident.setStatut("ASSIGNE");
        } else if (incident.getStatut().equals("EN_COURS")) {
            incident.setStatut("EN_COURS");
        } else {
            incident.setStatut("ASSIGNE");
        }
        if (!ancienStatut.equals(incident.getStatut())) {
            enregistrerChangement(id, ancienStatut, incident.getStatut());
        }

        System.out.println("Technicien " + incident.getTechnicienAssigne()
                + " assigné à l'incident #" + incident.getId());

        return repository.save(incident);
    }

    /**
     * Calcule le délai cible de résolution (en heures) selon la priorité, plafonné.
     * Deux smells volontaires (semaine 6) : nombres magiques (plafonds/facteurs codés en dur)
     * et chaîne de conditions répétée sur une String (la même structure « facteur × heures,
     * plafonné » est répétée 3 fois). À réusiner avec des constantes nommées et un enum Priorite
     * (voir aussi le smell Primitive Obsession documenté sur {@link ca.cegep.incidents.model.Incident}).
     */
    public int calculerDelaiCibleHeures(String priorite, int heuresEcoulees) {
        int delai = 0;
        if (heuresEcoulees > 0) {
            if (priorite.equals("HAUTE")) {
                delai = heuresEcoulees * 2;
                if (delai > 4) {
                    delai = 4;
                }
            } else if (priorite.equals("MOYENNE")) {
                delai = heuresEcoulees * 1;
                if (delai > 24) {
                    delai = 24;
                }
            } else {
                delai = heuresEcoulees / 2;
                if (delai > 72) {
                    delai = 72;
                }
            }
        }
        return delai;
    }

public String exporterCsv() {
    StringBuilder csv = new StringBuilder("id,description,priorite,statut,posteId,dateSignalement,technicienAssigne\n");
    for (Incident incident : repository.findAll()) {
        csv.append(incident.getId()).append(',')
           .append('"').append(incident.getDescription().replace("\"", "\"\"")).append('"').append(',')
           .append(incident.getPriorite()).append(',')
           .append(incident.getStatut()).append(',')
           .append(incident.getPosteId()).append(',')
           .append(incident.getDateSignalement()).append(',')
           .append(incident.getTechnicienAssigne() == null ? "" : incident.getTechnicienAssigne())
           .append('\n');
    }
    return csv.toString();
}

    public List<ChangementStatut> historique(Long id) {
        trouver(id);
        return historiques.getOrDefault(id, List.of());
    }
}
