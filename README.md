# SPLSD-41 — Chat multicast cu corutine Kotlin

Proiect de laborator pentru **Sisteme Distribuite**, extins din aplicația din Laboratorul 8 (profesor–studenți + MessageManager TCP).

## Arhitectură

Sistemul este format din microservicii independente, conectate prin **MessageManager** (broker TCP), folosind **coregrafie** (fiecare serviciu reacționează la evenimente, fără orchestrator central).

| Microserviciu | Port | Rol |
|---|---|---|
| `message-manager` | 1500 | Broker de mesaje (pub/sub + rutare) |
| `teacher-service` | 1600 | Funcționalitatea originală: întrebări profesor → studenți |
| `group-web-service` | 9080 (implicit) | Pagină web pentru selectarea subgrupului și trimiterea mesajului |
| `multicast-processor` | — | Procesor de flux: transformă mesajul multicast în mesaje individuale |
| `chat-service` (×4 instanțe) | — | Primește întrebări și mesaje multicast pentru un student |

### Flux multicast (coregrafie)

1. Utilizatorul deschide `http://localhost:9080` (sau portul setat prin `GROUP_WEB_PORT`)
2. Bifează studenții din subgrup și introduce mesajul
3. **GroupWebService** publică evenimentul `group_request` către broker (nu apelează direct chat-service)
4. **MessageManager** redirecționează evenimentul către **MulticastProcessor**
5. **MulticastProcessor** publică `multicast_created`, apoi câte un `chat_message` per destinatar
6. **MessageManager** livrează fiecare `chat_message` către instanța **ChatService** cu `studentId` corespunzător
7. Studenții selectați afișează mesajul în consolă

### Evenimente

| Eveniment | Format mesaj |
|---|---|
| `GroupMessageRequested` | `group_request 1,2,3 Salut!` |
| `MulticastMessageCreated` | `multicast_created 1,2,3 Salut!` |
| `StudentMessageDelivered` | `chat_message 2 Salut!` |

## Studenți demo

| ID | Nume | Username |
|---|---|---|
| 1 | Ana Popescu | ana.popescu |
| 2 | Mihai Ionescu | mihai.ionescu |
| 3 | Maria Georgescu | maria.georgescu |
| 4 | Andrei Stan | andrei.stan |

## Corutine Kotlin

Corutinele înlocuiesc `thread {}` din lab-ul original:

- **MessageManager**: `CoroutineScope(Dispatchers.IO)` pentru fiecare conexiune client
- **TeacherService / ChatService / MulticastProcessor**: `runBlocking`, `scope.launch`, `suspend fun`
- **TcpMessageConnection / TcpMessagePublisher**: `withContext(Dispatchers.IO)` pentru I/O pe socket fără blocarea thread-ului principal
- **GroupWebService**: handler-ele Ktor sunt `suspend` și trimit evenimente asincron

Fișiere cheie: `TcpMessageConnection.kt`, `MessageManagerApplication.kt`, `DefaultMulticastProcessor.kt`, `GroupWebApplication.kt`.

## SOLID

| Principiu | Aplicare |
|---|---|
| **S** — Single Responsibility | `GroupController` doar HTTP; `DefaultGroupMessageService` doar trimitere evenimente; `DefaultMulticastProcessor` doar transformare multicast |
| **O** — Open/Closed | `MulticastProcessor`, `MessagePublisher`, `StudentService` sunt interfețe — implementări noi fără modificarea consumatorilor |
| **L** — Liskov Substitution | `InMemoryStudentRepository`, `TcpMessagePublisher`, `DefaultMulticastProcessor` pot fi înlocuite cu mock-uri în teste |
| **I** — Interface Segregation | `MessagePublisher` și `MessageListener` separate (nu o interfață monolitică) |
| **D** — Dependency Inversion | Controllerele și procesorul depind de interfețe, nu de clase concrete TCP |

## Coregrafie vs orchestrare

- **Coregrafie**: fiecare serviciu ascultă/publică evenimente pe broker; nu există un „director” care să apeleze în lanț `group-web → multicast → chat`.
- **Orchestrare** (evitată): un singur serviciu central ar apela REST pe celelalte și le-ar controla secvențial.

Avantaj: serviciile pot rula pe mașini virtuale diferite; adăugarea unui nou consumator de evenimente nu modifică producătorul.

## Pornire locală (Maven)

### Cerințe

- Java 11+
- Maven 3.6+
- Python 3 (opțional, pentru GUI profesor)

### Build

```bash
cd sd
mvn clean package
```

### Rulare manuală (în terminale separate)

```bash
# 1. Broker
java -jar message-manager/target/message-manager-1.0-SNAPSHOT-jar-with-dependencies.jar

# 2. Procesor multicast
java -jar multicast-processor/target/multicast-processor-1.0-SNAPSHOT-jar-with-dependencies.jar

# 3. Web subgrup
java -jar group-web-service/target/group-web-service-1.0-SNAPSHOT-jar-with-dependencies.jar

# 4. Teacher (funcționalitate originală)
java -jar teacher-service/target/teacher-service-1.0-SNAPSHOT-jar-with-dependencies.jar

# 5. Chat service — câte o instanță per student
set STUDENT_ID=1 && set STUDENT_NAME=Ana Popescu && java -jar chat-service/target/chat-service-1.0-SNAPSHOT-jar-with-dependencies.jar
set STUDENT_ID=2 && set STUDENT_NAME=Mihai Ionescu && java -jar chat-service/target/chat-service-1.0-SNAPSHOT-jar-with-dependencies.jar
set STUDENT_ID=3 && set STUDENT_NAME=Maria Georgescu && java -jar chat-service/target/chat-service-1.0-SNAPSHOT-jar-with-dependencies.jar
set STUDENT_ID=4 && set STUDENT_NAME=Andrei Stan && java -jar chat-service/target/chat-service-1.0-SNAPSHOT-jar-with-dependencies.jar
```

### Docker Compose

```bash
mvn clean package
docker-compose up --build
```

## Testare multicast

1. Pornește toate serviciile (manual sau Docker Compose)
2. Deschide `http://localhost:9080` (dacă portul 8080 e ocupat de XAMPP/Apache, folosește `GROUP_WEB_PORT`)
3. Bifează **Ana Popescu**, **Mihai Ionescu**, **Maria Georgescu**
4. Scrie mesajul: `Laborator SPLSD-41 — mesaj de test`
5. Apasă **Trimite mesaj**
6. În consolele `chat-service` pentru ID 1, 2, 3 ar trebui să apară:
   ```
   [1] Mesaj multicast primit: "Laborator SPLSD-41 — mesaj de test"
   [2] Mesaj multicast primit: "Laborator SPLSD-41 — mesaj de test"
   [3] Mesaj multicast primit: "Laborator SPLSD-41 — mesaj de test"
   ```
7. Consola `chat-service-andrei` (ID 4) **nu** primește mesajul — nu a fost în subgrup

### Testare funcționalitate originală (profesor–student)

```bash
cd TeacherStudentGUI/src
python TeacherStudentGUI.py
```

Întrebare demo: `Unde se da al 3-lea razboi mondial?` → răspuns așteptat: `Pe Facebook`

## Teste unitare

```bash
mvn test
```

Teste în modulul `shared`:

- `StudentServiceTest` — date demo studenți
- `MulticastProcessorTest` — procesare mesaj multicast și creare subgrup
- `MessageFormatterTest` — parsare evenimente

## Diagrame

- `docs/sequence-diagram.puml` — flux multicast
- `docs/class-diagram.puml` — clase și interfețe principale

Generare imagine (PlantUML):

```bash
plantuml docs/sequence-diagram.puml docs/class-diagram.puml
```

## Structură proiect

```
sd/
├── shared/                 # Modele, interfețe, procesor multicast
├── message-manager/        # Broker TCP (extins din lab 8)
├── teacher-service/        # Profesor (funcționalitate păstrată)
├── chat-service/           # Student + recepție mesaje multicast
├── multicast-processor/    # Procesor flux multicast
├── group-web-service/      # UI web subgrup
├── TeacherStudentGUI/      # GUI original profesor
├── docs/                   # Diagrame PlantUML
└── docker-compose.yml
```

## Prezentare

Puncte de evidențiat la examen:

1. **Corutine** — procesare asincronă fără `thread`/`sleep`; I/O pe `Dispatchers.IO`
2. **Multicast** — un mesaj → N mesaje individuale prin `MulticastProcessor`
3. **Coregrafie** — evenimente pe broker, servicii decuplate
4. **SOLID** — interfețe pentru publisher, listener, processor, repository
5. **Compatibilitate lab 8** — TCP sockets, MessageManager, flux profesor–student păstrat
