package ca.cegep.incidents.service;

import ca.cegep.incidents.model.Incident;
import ca.cegep.incidents.model.Local;
import ca.cegep.incidents.model.Poste;
import ca.cegep.incidents.repository.IncidentRepository;
import ca.cegep.incidents.repository.LocalRepository;
import ca.cegep.incidents.repository.PosteRepository;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class StatistiquesService {

    private final IncidentRepository incidentRepository;
    private final LocalRepository localRepository;
    private final PosteRepository posteRepository;

    public StatistiquesService(IncidentRepository incidentRepository, LocalRepository localRepository,
            PosteRepository posteRepository) {
        this.incidentRepository = incidentRepository;
        this.localRepository = localRepository;
        this.posteRepository = posteRepository;
    }

    public Statistiques calculer() {
        List<Incident> incidents = incidentRepository.findAll();
        Map<Long, Poste> postes = new LinkedHashMap<>();
        Map<Long, Integer> incidentsParPoste = new LinkedHashMap<>();
        for (Poste poste : posteRepository.findAll()) {
            postes.put(poste.getId(), poste);
        }

        List<LocalStatistique> incidentsParLocal = new ArrayList<>();
        for (Local local : localRepository.findAll()) {
            long nombreOuverts = incidents.stream()
                    .filter(incident -> "OUVERT".equals(incident.getStatut())
                            || "ASSIGNE".equals(incident.getStatut())
                            || "EN_COURS".equals(incident.getStatut()))
                    .filter(incident -> {
                        Poste poste = postes.get(incident.getPosteId());
                        return poste != null && local.getId().equals(poste.getLocalId());
                    })
                    .count();
            incidentsParLocal.add(new LocalStatistique(local.getId(), local.getNom(), nombreOuverts));
        }

        long dureeTotaleSecondes = 0;
        long incidentsResolus = 0;
        for (Incident incident : incidents) {
            if (incident.getDateSignalement() != null && incident.getDateResolution() != null) {
                dureeTotaleSecondes += Duration.between(
                        incident.getDateSignalement(), incident.getDateResolution()).getSeconds();
                incidentsResolus++;
            }
            if (incident.getPosteId() != null && postes.containsKey(incident.getPosteId())) {
                incidentsParPoste.merge(incident.getPosteId(), 1, Integer::sum);
            }
        }

        PosteStatistique postePlusSignale = null;
        for (Map.Entry<Long, Integer> entree : incidentsParPoste.entrySet()) {
            if (postePlusSignale == null || entree.getValue() > postePlusSignale.nombreIncidents()) {
                Poste poste = postes.get(entree.getKey());
                Local local = localRepository.findById(poste.getLocalId()).orElse(null);
                postePlusSignale = new PosteStatistique(
                        poste.getId(), poste.getNumero(), local == null ? null : local.getNom(), entree.getValue());
            }
        }

        Double moyenneHeures = incidentsResolus == 0 ? null
                : dureeTotaleSecondes / (double) incidentsResolus / 3600;
        return new Statistiques(incidentsParLocal, moyenneHeures, postePlusSignale);
    }

    public record Statistiques(List<LocalStatistique> incidentsOuvertsParLocal,
            Double tempsMoyenResolutionHeures, PosteStatistique postePlusSignale) {
    }

    public record LocalStatistique(Long localId, String nomLocal, long nombreIncidentsOuverts) {
    }

    public record PosteStatistique(Long posteId, String numeroPoste, String nomLocal, int nombreIncidents) {
    }
}
