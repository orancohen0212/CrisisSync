# סיכום שינויים: שילוב `braude-ocsf-plus` (דיאגרמות UML + תשתית Maven + `common`)

מסמך זה מתעד את כל השינויים שבוצעו בענף `main` (כרגע **לא** עברו `commit` או `push`, לצורך קבלת פידבק מהצוות וכהכנה להצגה ולהגנה מול המרצים).  
הענף `feat/client-ui` נשאר שמור ללא שינוי ב-commit `28fc498`.

---

## 1. רקע ומטרת המעבר ל-`braude-ocsf-plus`

במקור המערכת עבדה ישירות מול שכבת `ocsf` (`AbstractClient` / `AbstractServer` / `ConnectionToClient`) ועם מחלקת עטיפה ידנית (`ProtocolMessage`).  
השילוב של ספריית הקורס **`braude-ocsf-plus`** (`il.ac.braude.ocsfplus`) מוסיף שכבת תקשורת גנרית מעל `ocsf` תוך שמירה על עקרונות תכנון מרכזיים:

1. **Open-Closed Principle (OCP):** `EnhancedClient` ו-`EnhancedServer` יורשים מ-`AbstractClient` ומ-`AbstractServer` ומרחיבים אותם **בלי לשנות שורה אחת בקוד המקור של OCSF** (ואף מסמנים ב-`EnhancedServer` את ה-hooks של OCSF כ-`final` / `{leaf}`).
2. **Request-Response אסינכרוני (`CompletableFuture` + `correlationId`):** `EnhancedClient.sendRequest(...)` מייצר `correlationId` ייחודי ומחזיר `CompletableFuture<MessageEnvelope>`. כך תגובות ישירות חוזרות בדיוק לקריאה ששלחה אותן, בעוד שדחיפות שרת (`correlationId == null`) מנותבות למאזיני `onPush(...)`.
3. **Command Dispatcher בשרת:** `EnhancedServer` מחליף בלוקים גדולים של `switch/case` ברישום ממוקד דרך `registerHandler(action, handler)` עם הממשק הפונקציונלי `RequestHandler` ובגבול חריגות מובנה.
4. **ניהול סשנים, קבוצות ו-Broadcast (`ClientSessionManager`):** תמיכה אחידה ב-Unicast (`sendToClient`), Multicast לקבוצות תפקיד (`joinGroup` + `sendToGroup`), Broadcast לכל הלקוחות (`broadcast`), וניקוי אוטומטי בניתוק (`onClientConnected` / `onClientDisconnected`).

---

## 2. שינויים בדיאגרמות ה-UML (`uml/*.puml`)

### 2.1 `uml/PackageDiagram.puml`
- **מה שונה:**
  - נוספה החבילה `ocsfplus <<framework>>` מעל `ocsf <<framework>>`, עם התלות `ocsfplus ..> ocsf : <<import>>`.
  - בצד הלקוח: הוחלף `client.control ..> ocsf` ב-`client.control ..> ocsfplus`.
  - בצד השרת: `server.control` מייבא `ocsfplus`, ובנוסף נשמרה התלות `server.control ..> ocsf : <<import>>`.
  - בשכבה המשותפת: הוסרה התלות `common.protocol ..> common.entity` (כי `ProtocolMessage` הוסר), ונוספה `common.protocol ..> common.enums : <<import>>`.
  - עודכנו ההערות של `client.control`, `server.control`, `common.protocol`, `ocsfplus` והערת השכבות התחתונה.
- **למה:**
  - לשקף את שכבת הביניים `ocsfplus` מעל `ocsf`.
  - בצד הלקוח ההפרדה מוחלטת (`client.control` לא מייבא `ocsf` כלל), בעוד שבצד השרת `RequestHandler` ו-`onClientConnected`/`onClientDisconnected` מקבלים פרמטר מסוג `ocsf.server.ConnectionToClient` ולכן `server.control` חייב לייבא גם את `ocsf`.
  - `common.protocol` כבר לא תלוי בישויות (`common.entity`), אך `ReportRequest` שבו משתמש ב-`ReportType` מתוך `common.enums`.

### 2.2 `uml/ClassDiagram.puml`
- **מה שונה:**
  - **תשתית `ocsfplus`:** נוספו המחלקות `EnhancedClient`, `EnhancedServer`, `ClientSessionManager`, `RequestHandler`, `MessageEnvelope` (עם שדות `{readOnly}`, `serializableList`, `payloadAs` ומתודות המפעל הסטטיות), ו-`ResponseStatus` (`OK`, `CONFLICT`, `NOT_FOUND`, `BAD_REQUEST`, `ERROR`).
  - **קשרי ירושה:** `EnhancedClient --|> AbstractClient`, `EnhancedServer --|> AbstractServer`, `CrisisSyncClient --|> EnhancedClient`, `CrisisSyncServer --|> EnhancedServer`.
  - **עקביות `{leaf}` על מתודות `final`:** סומן `{leaf}` על כל המתודות ה-`final` ב-OCSF (`AbstractClient`: `openConnection`, `sendToServer`, `isConnected`; `AbstractServer`: `listen` — בעוד `sendToAllClients` אינה `final`; `ConnectionToClient`: `sendToClient`, `close`) ועל 4 ה-overrides הסופיים ב-`EnhancedServer` (`clientConnected`, `clientDisconnected`, `clientException`, `handleMessageFromClient`).
  - **`ConnectionToClient`:** נוספו `+ setInfo(infoType : String, info : Object) : void` ו-`+ getInfo(infoType : String) : Object`.
  - **`CrisisSyncClient`:** הוסרו השדה `connected` (קיים דרך `isConnected()` ב-`AbstractClient`) והמתודה `sendRequest(...)` (מורשת מ-`EnhancedClient.sendRequest(Enum<?>, Serializable)` כדי למנוע overload כפול).
  - **`CrisisSyncServer`:** הוסר `activeConnections` והוחלפו המתודות במודל החדש (`registerHandlers()`, `broadcastStatusUpdate(MessageEnvelope)`, `notifyGroup(String, MessageEnvelope)`, `onClientConnected`, `onClientDisconnected`).
  - **`MessageAction`:** הוסר `CONFLICT_ERROR` (מיוצג ע"י `ResponseStatus.CONFLICT` תוך שמירה על פעולת הבקשה המקורית) ונוספו `TASKS_UPDATED` ו-`REPORT_READY`.
  - **DTO-ים לבקשות מוקלדות:** נוספו `ReservePackageRequest` (`taskId`, `resourceIds : ArrayList<Integer>`) ו-`ReportRequest` (`reportType`, `targetMonth`) עם קשרי יצירה מ-`DispatchClientControl` ומ-`ReportClientControl`.
  - **התאמות שליפה ותצוגה:**
    - נוספו `ClientConnectionViewData.clientId : String`, `ReportClientControl.handleReportReadyPush(MessageEnvelope)`, `ResourceDAO.findAllResources()`, `ResourceControl.getAllResources()`, `EventTaskDAO.findEventTasksByTaskId(int)`, ו-`TaskLifecycleControl.getEventTasks(int)`.
    - בכל ה-Client Controls הוחלף הטיפוס `ProtocolMessage` ב-`MessageEnvelope`.
  - **הערות עיצוב (Section 9):** נוספו הערות המתעדות את שני ערוצי ה-callback בלקוח (`CompletableFuture` ו-`onPush`), הרצה על ה-thread של OCSF ולכן מעבר חובה דרך `Platform.runLater(...)`, שמירת זהות המשתמש (`userId` ו-`role` ב-`conn.setInfo` + `joinGroup` בעת `LOGIN`), מיפוי החריגות האחיד בשרת, המטען האחיד לכל action של Push, הסיבה לסטריאוטיפ `<<entity>>` של `MessageEnvelope`, וחובת מימוש `Serializable`.
- **למה:** להבטיח התאמה מדויקת 1-ל-1 בין ה-UML לקוד (קריטי להגנה), לסגור את כל פערי הטיפוסיות והסריאליזציה (`ArrayList<Integer>`, `serializableList`), ולמנוע עמימות לגבי זיהוי המשתמש והטיפול ב-threads של JavaFX.

### 2.3 `uml/Sequence1_ReserveResourcePackage.puml`
- **מה שונה:**
  - החלפת `ProtocolMessage` ב-`MessageEnvelope` ובקשות שריון עם `ReservePackageRequest(taskId, resourceIds)`.
  - הוספת הערה מפורשת על שמירת `userId`/`role` ב-`LOGIN` באמצעות `conn.setInfo(...)` ו-`joinGroup(...)`, וקריאת `dispatcherId`/`commanderId` מתוך `conn.getInfo("userId")` בשרת (ולא מהלקוח).
  - מיפוי חריגות אחיד בכל ענפי ה-`break` וה-deadlock (כולל הפיכת התנגשות בענף (b) מ-`return false` ל-`<<throws IllegalStateException>>`):
    - `SecurityException` (אין הרשאה) ← `MessageEnvelope.error(...)` (`ERROR`).
    - `IllegalArgumentException` (אי-התאמת חבילה) ← `MessageEnvelope.badRequest(...)` (`BAD_REQUEST`).
    - `IllegalStateException` (משימה לא מוכנה / כבר הסתיימה / בוטלה / התנגשות / deadlock) ← `MessageEnvelope.conflict(...)` (`CONFLICT`).
  - מקור מפורש לנתוני העדכון לפני השידור: `ResourceControl.getResourceStatuses(...)` בענף (a), `ResourceControl.getAllResources()` בענפים (c) ו-(d), ו-`TaskLifecycleControl.getEventTasks(taskId)` בכל שלושת הענפים.
  - סדר שליחה מדויק ב-`EnhancedServer`: השידורים (`broadcast` של `BROADCAST_UPDATE` עם `ArrayList<Resource>`, ו-`notifyGroup` של `TASKS_UPDATED` עם `ArrayList<Task>` לקבוצות `"DISPATCHER"` ו-`"FIELD_COMMANDER"`) מתבצעים מתוך ה-`RequestHandler` **לפני** החזרת `MessageEnvelope.ok(...)` לשולח (חיוני גם בענפים (c) ו-(d) כדי ש-`CompletableFuture` של השולח יושלם).
  - פתרון אילוץ `MessageEnvelope.conflict(...)` בענף (b): כיוון ש-`MessageEnvelope.conflict` שולח `payload = null`, השרת שולח קודם **Unicast push** ללקוח שהפסיד (`getSessionManager().sendToClient(client, MessageEnvelope.push(BROADCAST_UPDATE, serializableList(currentStatuses)))`) כדי שטבלת המשאבים תתרענן, ומיד לאחר מכן מחזיר `CONFLICT` להצגת ה-Conflict Alert.
  - ענף (c) preview: תוצאת `affectedTasks` נעטפת ב-`MessageEnvelope.serializableList(affectedTasks)`.
- **למה:** מיישר לחלוטין את הדיאגרמה עם אופן הפעולה האמיתי של `EnhancedServer` / `EnhancedClient` (כולל סינכרון מול דרישות TEST-03 ו-NFR1.3), בלי עמימות לגבי מקור הנתונים, טיפוסי המטען או סטטוסי השגיאה.

### 2.4 `uml/Sequence2_SlaReports.puml`
- **מה שונה:**
  - בקשות `GENERATE_REPORT` ו-`VIEW_REPORT` שולחות `ReportRequest(type, targetMonth)`, ו-`adminId` נקרא מ-`conn.getInfo("userId")`.
  - הפרדת חוסר הרשאה (`<<throws SecurityException>>` → `MessageEnvelope.error`) מדוח שלא נמצא (`report == null` → `MessageEnvelope.notFound`).
  - בענף האוטומטי: השרת שולח `notifyGroup("SYSTEM_ADMIN", pushMsg)` עם `MessageEnvelope.push(REPORT_READY, targetMonth)` (מטען `String`), והדיאגרמה ממשיכה לצד הלקוח (`onPush(REPORT_READY, ...)` ← `ReportClientControl.handleReportReadyPush(pushMsg)` ← `AdminReportUI.showAlert(...)`).
  - תיקון ההערה של NFR2.1: במקום להזכיר worker thread נפרד שסותר `RequestHandler` סינכרוני, ההערה מציינת שכל חיבור לקוח ב-OCSF רץ על `ConnectionToClient` thread משלו ולכן האדמין לא חוסם את עמדות ה-Dispatcher.
- **למה:** משלים את זרימת הקצה-לקצה של `REPORT_READY`, מונע התנגשות מטענים עם `BROADCAST_UPDATE`, ומתאים במדויק לחוזה של `RequestHandler`.

### 2.5 `Activity1_ReserveAndRelease.puml` ו-`Activity2_SlaReport.puml`
- **לא שונו:** מתארות זרימה לוגית-עסקית ואינן תלויות בשכבת התקשורת (`OCSF` / `OCSF+`).

---

## 3. שינויים בתשתית Maven (`braude-ocsf-plus` וה-POM-ים)

- **יצירת המודול `braude-ocsf-plus/` והסרת `ocsf/` הישנה:**
  - הוקם המודול [braude-ocsf-plus/pom.xml](file:///c:/Users/oranc/Desktop/CrisisSync/braude-ocsf-plus/pom.xml) (`il.ac.braude:braude-ocsf-plus:2.0.0`, Java 25) שמכיל הן את חבילות `ocsf.*` (שהועתקו מ-`ocsf/` המקורית), הן את 6 הקבצים של `il.ac.braude.ocsfplus.*`, והן את [braude-ocsf-plus/README.md](file:///c:/Users/oranc/Desktop/CrisisSync/braude-ocsf-plus/README.md) ואת בדיקת התשתית [OcsfPlusFrameworkTest.java](file:///c:/Users/oranc/Desktop/CrisisSync/braude-ocsf-plus/src/test/java/il/ac/braude/ocsfplus/OcsfPlusFrameworkTest.java) (ללא עריכת קוד הקורס).
  - תיקיית `ocsf/` הישנה נמחקה לחלוטין. **למה:** ספריית `braude-ocsf-plus` כבר כוללת את `ocsf.*` בפנים; השארת שתי תיקיות הייתה יוצרת כפילות מחלקות וקריסה/התנגשות באריזת `maven-shade-plugin` ב-JAR-ים הסופיים.
  - ב-`braude-ocsf-plus/pom.xml` קובעו `<maven.compiler.release>25</maven.compiler.release>` וגרסת `maven-compiler-plugin` `3.14.0` לצד `maven-surefire-plugin` `3.5.2` (כי ל-POM של הספרייה אין `parent`).
- **עדכון קובצי POM ותיעוד:**
  - [pom.xml](file:///c:/Users/oranc/Desktop/CrisisSync/pom.xml): החלפת `<module>ocsf</module>` ב-`<module>braude-ocsf-plus</module>` ועדכון `<dependencyManagement>` ל-`il.ac.braude:braude-ocsf-plus:2.0.0`.
  - [client/pom.xml](file:///c:/Users/oranc/Desktop/CrisisSync/client/pom.xml) ו-[server/pom.xml](file:///c:/Users/oranc/Desktop/CrisisSync/server/pom.xml): החלפת התלות ב-`ocsf` לתלות ב-`il.ac.braude:braude-ocsf-plus`.
  - [common/pom.xml](file:///c:/Users/oranc/Desktop/CrisisSync/common/pom.xml): הוספת `braude-ocsf-plus` ב-**`<scope>test</scope>` בלבד**. **למה:** אכיפה אוטומטית של `PackageDiagram.puml` — קוד הייצור של `common` (`src/main`) לא יכול לתלות ב-`ocsfplus`, בעוד טסטי החוזה (`src/test`) יכולים לבדוק סריאליזציה של `MessageEnvelope` ו-`ResponseStatus`.
  - [libs/README.md](file:///c:/Users/oranc/Desktop/CrisisSync/libs/README.md): עודכן לשקף את המודול המשולב `braude-ocsf-plus`.

---

## 4. שינויים במודול `common`

- **מחיקת `ProtocolMessage.java`:** הוסרה לטובת `il.ac.braude.ocsfplus.protocol.MessageEnvelope` ו-`ResponseStatus`.
- **[MessageAction.java](file:///c:/Users/oranc/Desktop/CrisisSync/common/src/main/java/common/protocol/MessageAction.java):**
  - הוסר `CONFLICT_ERROR` (מוחלף ע"י `ResponseStatus.CONFLICT`).
  - נוספו `TASKS_UPDATED` ו-`REPORT_READY` להתאמה 1-ל-1 ל-`ClassDiagram.puml`.
- **[ReportType.java](file:///c:/Users/oranc/Desktop/CrisisSync/common/src/main/java/common/enums/ReportType.java):** נוסף (`SLA_COMPLIANCE`, `RESOURCE_UTILIZATION`) כדי לתמוך ב-`ReportRequest` ובעקביות עם `ClassDiagram.puml`.
- **[ReservePackageRequest.java](file:///c:/Users/oranc/Desktop/CrisisSync/common/src/main/java/common/protocol/ReservePackageRequest.java) ו-[ReportRequest.java](file:///c:/Users/oranc/Desktop/CrisisSync/common/src/main/java/common/protocol/ReportRequest.java):**
  - DTO-ים בלתי-ניתנים לשינוי (`final` + `Serializable`) התואמים 1-ל-1 ל-`ClassDiagram.puml` (ב-`ReservePackageRequest` העתקה הגנתית ל-`ArrayList<Integer>` ו-getter שמחזיר `Collections.unmodifiableList(...)`; ב-`ReportRequest` אימות פורמט `yyyy-MM` בבנאי באמצעות `YearMonth.parse`).
- **[ContractSerializationTest.java](file:///c:/Users/oranc/Desktop/CrisisSync/common/src/test/java/common/protocol/ContractSerializationTest.java):**
  - הותאם לבדוק סריאליזציה מלאה (Round-trip) של `MessageEnvelope` עם `BROADCAST_UPDATE` (`serializableList`), `UPDATE_EQUIPMENT` (`request`, `ok`, `conflict` + `payload == null`, `notFound`, `badRequest`, `error`), `ReservePackageRequest`, `ReportRequest` (כולל דחיית פורמט חודש שגוי ב-`DateTimeParseException`), ו-`REPORT_READY` (`String`), לצד שמירת בדיקות מיפוי ה-Enums ל-DB.

---

## 5. יישור השלדים המשותפים ב-`main` ו-[WORK_PLAN.md](file:///c:/Users/oranc/Desktop/CrisisSync/WORK_PLAN.md)

כדי שהריפו הראשי (`main`) יתקמפל ויתאים ל-UML המעודכן כבר לפני מיזוג הענפים של השותפים:
- **[CrisisSyncClient.java](file:///c:/Users/oranc/Desktop/CrisisSync/client/src/main/java/client/control/CrisisSyncClient.java):** יורש מ-`EnhancedClient` (במקום `AbstractClient`), ללא השדה הכפול `connected`, ללא `isClientConnected()`, וללא דריסה מיותרת של `sendRequest` / `handleMessageFromServer`. ה-Javadoc מגדיר בבירור:
  - `CrisisSyncClient` **אינו** רושם מאזיני `onPush` בעצמו (מונע כפילות callback ומייתר את `setResourceClientControl`).
  - בניתוק, קריאות `sendRequest` נכשלות ב-`CompletableFuture` עם `IOException` (בלי בדיקת `isClientConnected()`).
  - בטסטים, `FakeCrisisSyncClient` יכול לקרוא ישירות ל-`protected handleMessageFromServer(MessageEnvelope)` כדי לבדוק את ה-futures וה-listeners האמיתיים של `EnhancedClient` בלי שרת חי.
- **[ResourceClientControl.java](file:///c:/Users/oranc/Desktop/CrisisSync/client/src/main/java/client/control/ResourceClientControl.java):** השלד עודכן לקבל `MessageEnvelope` ב-`handleResourcePushUpdate`, וה-Javadoc מתעד את הבעלות על רישום `client.onPush(MessageAction.BROADCAST_UPDATE, ...)` בבנאי, את העבודה מול `CompletableFuture` (`OK`/`CONFLICT`/`ERROR`/`IOException`), את קבלת ה-unicast push של השרת לפני `CONFLICT` (שנושא `payload == null`), ואת העברת כל עדכוני ה-UI דרך `Platform.runLater(...)`.
- **[ClientConnectionViewData.java](file:///c:/Users/oranc/Desktop/CrisisSync/server/src/main/java/server/control/ClientConnectionViewData.java):** נוסף השדה `clientId` (`getClientId()`, נכלל ב-`equals`/`hashCode`/`toString`) ובנאי בן 4 ארגומנטים; הבנאי בן 3 ארגומנטים סומן `@Deprecated(forRemoval = true)` כגשר זמני עד סיום ההגירה של השרת.
- **[WORK_PLAN.md](file:///c:/Users/oranc/Desktop/CrisisSync/WORK_PLAN.md):** עודכנו סעיפים 2.1, 3 ו"נקודת התחלה במאגר" כך שישקפו את `braude-ocsf-plus`, `EnhancedServer`/`EnhancedClient`, `MessageEnvelope`, `ResponseStatus` והאחריות של כל שותף (ללא הפניות ישנות ל-`ProtocolMessage`, `CONFLICT_ERROR` או `sendToAllClients`).

---

## 6. אימות שבוצע, השפעה על ענפי הצוות ותוכנית הגירה

### תוצאות אימות נוכחיות (על `main`, Java 25 — BellSoft Liberica Full JDK 25)
- `mvn -o test` עבר בהצלחה (`BUILD SUCCESS`) על כל 5 המודולים (`braude-ocsf-plus`, `crisissync-parent`, `common`, `server`, `client`):
  - `OcsfPlusFrameworkTest`: **1 טסט רץ, 1 עבר, 0 נכשלו, 0 שגיאות, 0 דולגו** (כולל חיבור TCP מקומי אמיתי, `joinGroup`, `sendToGroup`, וניקוי אוטומטי בניתוק).
  - `ContractSerializationTest`: **4 טסטים רצו, 4 עברו, 0 נכשלו, 0 שגיאות, 0 דולגו**.
- סריקה ב-`WORK_PLAN.md`, בקבצי ה-POM ובקבצי ה-Java אישרה **0 שאריות** של `ProtocolMessage`, `CONFLICT_ERROR` או `sendToAllClients`.
- תקינות כל 6 קובצי ה-`.puml`: **0 שאריות** מהמודל הקודם, ואיזון מלא של בלוקים ואקטיבציות (`Sequence1`: `118/118`, `Sequence2`: `44/44`).

### תוכנית הגירה לענפי הפיצ'ר (חובה מיד אחרי המיזוג ל-`main`)
כיוון שהמעבר ל-`braude-ocsf-plus` משנה את התשתית המשותפת, הענפים הקיימים לא יתקמפלו מיד עם משיכת `main` עד ליישור הקוד בהם:

| ענף | מה יישבר לאחר מיזוג `main` | מה השותף צריך לעשות בהגירה |
| :--- | :--- | :--- |
| **`feat/server`** (שותף 2) | `CrisisSyncServer` יורש מ-`AbstractServer` ודורס `clientConnected`, `clientDisconnected`, `clientException` (שהפכו `final` ב-`EnhancedServer`), ומשתמש ב-`sendToAllClients`, `ProtocolMessage` ו-`CONFLICT_ERROR`; גם `RaceTest` ו-`TestClient` משתמשים בחוזה הישן | למזג את `main`, להסב את `CrisisSyncServer` ל-`EnhancedServer` (`registerHandler` ל-`GET_EQUIPMENT`/`UPDATE_EQUIPMENT`, `onClientConnected`/`onClientDisconnected`, העברת `clientId` ל-`ClientConnectionViewData`, `getSessionManager().broadcast(MessageEnvelope.push(...))`, ו-unicast push + `MessageEnvelope.conflict(...)` בהתנגשות), ולהתאים את `RaceTest` ו-`TestClient` |
| **`feat/client-ui`** (שותף 3) | `ResourceClientControl`, `FakeCrisisSyncClient` ו-`ResourceClientControlTest` מבוססים על `ProtocolMessage`, `CONFLICT_ERROR` ו-`isClientConnected()` | למזג את `main`; להשאיר את `LoginUI` ו-`LogisticsUI` **ללא שינוי** (הפרדת ECB דרך `InventoryView`); להתאים את `ResourceClientControl` ל-`CompletableFuture<MessageEnvelope>` + רישום `onPush(BROADCAST_UPDATE, ...)` בבנאי, ואת `FakeCrisisSyncClient` לקריאה ישירה ל-`handleMessageFromServer(...)` |
| **`feat/db`** (שותף 1) | בענף קיימים שינויים שמחקו את `ocsf/`, `CrisisSyncClient` ו-`ResourceClientControl` ויצרו `ClientTransport.java`, `EquipmentView.java`, `EquipmentService.java` ו-POM-ים ישנים שתלויים ב-`ocsf` | בעבודה על קוד ה-DAO/DB (`DBConnection`, `JdbcResourceDAO`, `ResourceControl`) אין שינויים ל-OCSF+; בזמן המיזוג ל-`main` **אסור** לדרוס את `client/`, ה-POM-ים או `braude-ocsf-plus/` מהענף `feat/db` — יש לשלב רק את קבצי ה-`server.dao` / `ResourceControl` / הטסטים של שותף 1 |
| **`monitor-packaging`** / שותף 4 | תלוי בחיבור `CrisisSyncClient` ו-`ServerMonitorUI` | לממש `CrisisSyncClient.connectToServer`, לחבר `setOnDisconnected`, להציג `clientId` ב-`ServerMonitorUI`, ולארוז את שני ה-JAR-ים עם `maven-shade-plugin` |

### נוהל Git מומלץ לפרסום השינויים
כדי לא להפתיע את השותפים בדחיפה ישירה ל-`main`, מומלץ לדחוף את השינויים לענף אינטגרציה ייעודי (למשל `feat/integrate-ocsf-plus`) בחלוקה ל-commits לוגיים ברורים, ולפתוח ממנו **Pull Request** ל-`main`:
1. `Update UML diagrams for braude-ocsf-plus layer` (`uml/*.puml`)
2. `Replace ocsf module with braude-ocsf-plus and update POMs` (`braude-ocsf-plus/`, `ocsf/`, `pom.xml`, `*/pom.xml`, `libs/README.md`)
3. `Migrate common protocol contracts to MessageEnvelope and request DTOs` (`common/`)
4. `Align shared main skeletons and WORK_PLAN.md with OCSF+` (`CrisisSyncClient`, `ResourceClientControl`, `ClientConnectionViewData`, `WORK_PLAN.md`)
