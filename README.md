# IoT Monitoring & Alert System (Sujet 5 - systèmes répartis)

Projet Java 17 / Maven conçu pour être ouvert dans Visual Studio Code. Il simule des capteurs et implémente les 3 blocs fonctionnels du sujet :
1. envoi périodique de petites trames UDP par une flotte de capteurs;
2. Gateway UDP qui valide les trames et les transforme en messages JMS;
3. alertes critiques routées vers un sous-système d'intervention selon les seuils.

Un dashboard console en écoute aussi les mesures et alertes (fonction bonus de démonstration).

## Pré-requis Windows
- JDK 17 (ou plus récent compatible avec Maven)
- VS Code + **Extension Pack for Java** + **Maven for Java**
- Maven 3.8+
- Apache ActiveMQ Classic 5.x (broker local)

## Démarrage rapide (Windows)
1. Démarre ActiveMQ (`activemq.bat start`), console sur http://localhost:8161 (admin/admin).
2. Double-clique `scripts\start-all.cmd` : il compile puis ouvre une fenêtre par composant, dans le bon ordre.

### Ordre de démarrage (important)
Les topics ne sont pas durables : un message publié avant qu'un abonné soit connecté est perdu.
Ordre : AlertService → Interventions + Dashboard → Gateway → Capteurs.

### Lancement manuel
`mvn clean compile`, puis un terminal par composant (depuis la racine) :
```bash
mvn exec:java -Dexec.mainClass=iot.alerts.AlertService
mvn exec:java -Dexec.mainClass=iot.intervention.InterventionService -Dexec.args="COOLING"
mvn exec:java -Dexec.mainClass=iot.intervention.InterventionService -Dexec.args="MAINTENANCE"
mvn exec:java -Dexec.mainClass=iot.intervention.InterventionService -Dexec.args="SECURITY"
mvn exec:java -Dexec.mainClass=iot.dashboard.Dashboard            # option: -Dexec.args="clear"
mvn exec:java -Dexec.mainClass=iot.gateway.Gateway
mvn exec:java -Dexec.mainClass=iot.sensors.Sensor -Dexec.args="S1 5000 3"
```
`InterventionService` accepte `COOLING`, `MAINTENANCE`, `SECURITY` ou `ALL` (défaut). Chaque instance ne reçoit que
son sous-système grâce à un sélecteur JMS sur la propriété `targetSubsystem`.

## Seuils et routage
| Condition | Sous-système |
|---|---|
| Température > 40 °C | Refroidissement (`COOLING`) |
| Humidité > 80 % | Maintenance (`MAINTENANCE`) |
| Température > 50 °C (risque incendie) | Sécurité (`SECURITY`), en plus du refroidissement |

Une alerte peut donc être envoyée à plusieurs sous-systèmes.

## Plateforme web
Une page de supervision en temps réel est servie par `iot.web.WebServer` : http://localhost:8080
- Cartes des capteurs (température, humidité, état NORMAL/CRITIQUE/HORS LIGNE, mini-courbes avec seuil)
- Compteurs : capteurs en ligne, mesures, alertes, interventions
- Un panneau par sous-système d'intervention (Refroidissement, Maintenance, Sécurité)
- Tableau des dernières alertes, thème clair/sombre

`start-all.cmd` la lance et ouvre le navigateur. Lancement manuel :
```bash
mvn exec:java -Dexec.mainClass=iot.web.WebServer            # port 8080 par défaut
mvn exec:java -Dexec.mainClass=iot.web.WebServer -Dexec.args="9090"
```
Le serveur n'écoute que sur `localhost`. Aucune dépendance supplémentaire (serveur HTTP du JDK + Server-Sent Events).

## Format UDP
`ID_CAPTEUR;TEMPERATURE;HUMIDITE;TIMESTAMP_MILLISECONDES`
Exemple: `S1;28.4;63.2;1790000000000`

## Topics JMS
- `iot.sensors`: Gateway publie les mesures validées; AlertService et Dashboard s'y abonnent.
- `iot.alerts`: AlertService publie les alertes; Dashboard s'y abonne.
- `iot.intervention`: AlertService publie les alertes critiques routées; InterventionService s'y abonne.

Les destinations sont des Topics (diffusion). Le routage vers l'équipe cible est indiqué par la propriété JMS `targetSubsystem` et dans le contenu du message.

## Dépannage
- `Connection refused`: vérifier qu'ActiveMQ est lancé et écoute au port 61616.
- UDP déjà utilisé: fermer l'ancienne Gateway ou changer le port (passer le port à Gateway; faire correspondre le port côté capteurs).
- `mvn` non reconnu: installer Maven et ajouter `bin` au PATH, ou utiliser Maven intégré à VS Code.
- Arrêter chaque composant: `Ctrl+C` dans son terminal.

## Limite / précision de la simulation
Les capteurs et les sous-systèmes d'intervention sont simulés par des programmes Java sur la même machine. Aucun matériel IoT ou intervention réelle n'est utilisé.
