# מטלה 2 – מה נשאר ואיך מתחלקים

הגשה: **יום ה' 17.12, עד 08:30**.  
## 1. מצב נוכחי

| חלק | משקל | מצב |
|---|---|---|
| א' – Activity, Class, Sequence, Package | 50% | **הושלם** ב-puml וב-vpp. נשארו רק פעולות סיום (סעיף 2.4). |
| ב' – אב-טיפוס מבוזר (שרת + 3 לקוחות) | 35% | **לא התחיל.** אין עדיין קוד, SQL או JAR. |
| ג' – SCRUM ותיעוד ב-GitHub | 15% | **לא התחיל.** אין SPRINT_BACKLOG.md, ARCHITECTURE.md, מאגר GitHub או .gitignore. |

## 2. מה עושים בכל חלק

### 2.1 חלק ב' – אב-טיפוס (35%)
אב-טיפוס קטן שמטפל **רק בטבלת Equipment**. הוא לא כל מערכת CrisisSync.

1. **מסד נתונים.** מריצים ב-MySQL Workbench את סקריפט ה-SQL מההנחיות (עמ' 4), כמו שהוא. שומרים אותו גם כקובץ `crisissync_proto.sql` במאגר.
2. **שרת (OCSF+ + JDBC):**
   - השרת מאזין על פורט, ופרטי ההתחברות ל-MySQL נמצאים **רק בו**.
   - שכבת DAO עם PreparedStatement מטפלת בפעולות:
     - שליפת כל הציוד (SELECT).
     - עדכון status ו-current_station_id, עם `last_status_update = NOW()`.
   - **מניעת Race Condition.** מומלצת אופציה א' (נעילה אופטימית), כי היא מתאימה למתודה `updateEquipmentStatusOptimistic(..., expectedVersion)` שכבר יש במודל:
     - השרת מריץ `UPDATE ... WHERE equipment_id=? AND version=?` (ובשריון ל-`Reserved` גם `AND status='Available'`), ומעלה את `version` ב-1.
     - אם הפקודה מחזירה 1: העדכון הצליח, והשרת משדר `getSessionManager().broadcast(MessageEnvelope.push(MessageAction.BROADCAST_UPDATE, ...))` ומחזיר `MessageEnvelope.ok(request, updated)`.
     - אם היא מחזירה 0: השרת שולח קודם Unicast push עם הרשימה העדכנית (`getSessionManager().sendToClient(client, MessageEnvelope.push(MessageAction.BROADCAST_UPDATE, ...))`) ומיד מחזיר `MessageEnvelope.conflict(request, reason)` רק ללקוח שנכשל.
3. **ממשק השרת (JavaFX):**
   - טבלה של הלקוחות המחוברים: IP, Host Name וסטטוס CONNECTED/DISCONNECTED, שמתעדכנת מיד בניתוק.
   - יומן (TextArea) שמתעד כל בקשה, כל SELECT ו-UPDATE, מי זכה ומי נחסם.
4. **לקוח (JavaFX):**
   - **מסך כניסה** עם שדות IP ו-Port. **אסור לקבע localhost בקוד.**
   - **TableView של הציוד.** בחירת שורה, בחירת סטטוס מ-ComboBox (Available / Reserved / OutOfService), הזנת מספר תחנה ולחיצה על "עדכן".
   - **משוב:** הודעה ירוקה בהצלחה, ו-Conflict Alert בהתנגשות.
   - **עדכון אוטומטי:** הטבלה מתעדכנת מעצמה כשמגיע broadcast, בלי כפתור Refresh.
5. **שני קובצי JAR נפרדים:** `G<NN>_Prototype_Server.jar` ו-`G<NN>_Prototype_Client.jar`. הם נבנים על BellSoft Liberica **Full** JDK 25, שכולל את JavaFX, ומכילים את OCSF+ (`braude-ocsf-plus`) ו-MySQL Connector/J.
6. **תרגול של תרחיש ההגנה על 4 מחשבים:**
   1. חיבור וניתוק לקוח, ובדיקה שהסטטוס מתעדכן בשרת.
   2. פעולת READ.
   3. פעולת WRITE עם סנכרון חי, ובדיקה ב-Workbench.
   4. שלושה לקוחות מעדכנים את פריט 101 לתחנות שונות **באותו רגע**. רק אחד מצליח, השניים האחרים מקבלים Conflict, וכל המסכים מציגים את אותו מצב שיש ב-DB.

> **כדאי לקרוא לקוד באותם שמות כמו במודל:** CrisisSyncServer (`extends EnhancedServer`), CrisisSyncClient (`extends EnhancedClient`), ResourceClientControl, LogisticsUI, ServerMonitorUI, ResourceDAO, MessageEnvelope / ResponseStatus, MessageAction (GET_EQUIPMENT / UPDATE_EQUIPMENT / BROADCAST_UPDATE), EquipmentRowViewData, ClientConnectionViewData. בהגנה בודקים את "ההתאמה בין UML לקוד".

### 2.2 חלק ג' – SCRUM ותיעוד (15%)
1. **`SPRINT_BACKLOG.md`**
   - **בראש הקובץ:** מספר הקבוצה, ולכל אחד מ-4 החברים שם מלא, ת"ז ומייל מכללה.
   - **תפקידים:** Product Owner ו-Scrum Master, ותחום אחריות לכל חבר.
   - **Product Backlog:** כל משימות הפיתוח **עד מטלה 3**, כלומר כל המערכת לפי REQUIREMENTS.md ולא רק האב-טיפוס.
   - **4 ספרינטים שבועיים.** לכל ספרינט: Sprint Goal, משימות, הערכת שעות, אחראי וסטטוס (Done / Carried over).
     - ספרינטים 1–2 (20.11–3.12) כבר עברו, ונכתבים כ-Done עם הדיאגרמות שהושלמו.
2. **`ARCHITECTURE.md`** בתיקיית השורש של המאגר, עם 4 חלקים:
   1. פרטי הקבוצה וטבלת חלוקת אחריות.
   2. תמונות **PNG** של כל 6 הדיאגרמות.
   3. הסבר על ה-Design Pattern (Strategy, ובנוסף Simple Factory).
   4. הסבר טכני על מנגנון מניעת ה-Race Condition באב-טיפוס.
3. **GitHub**
   - מאגר עם כל קוד השרת והלקוח, קובצי puml, PNG, vpp, SQL, שני קובצי ה-md ו-.gitignore.
   - ב-.gitignore חייבים להופיע: `.idea/`, `*.iml`, `target/`, `out/`, `*.class`, `*.vpp.bak`, `*.vpp.lck`.
   - **כל אחד מ-4 החברים עושה commits משמעותיים בתחום שלו.**

### 2.3 הגשה
- **קובץ ZIP אחד** (לא RAR) בשם `G<NN>_Assignment2.zip`. בתיקיית השורש שלו יש **בדיוק 5 קבצים**, בלי תיקיות:
  - `G<NN>_Assignment2.vpp`
  - `SPRINT_BACKLOG.md`
  - `ARCHITECTURE.md`
  - `G<NN>_Prototype_Server.jar`
  - `G<NN>_Prototype_Client.jar`
- **מגיש נציג אחד** ב-Moodle, עם קישור ל-GitHub בהערות ההגשה. צריך לוודא שהסטטוס הוא "הוגש" ולא טיוטה.
- **טעות בפורמט, בשמות הקבצים או בגרסאות הכלים מורידה 6 נקודות.** איחור מוריד 10 נקודות ליום.

### 2.4 סגירת חלק א'
1. פותחים את ה-vpp ב-**Visual Paradigm 18.1**, עוברים על 6 הדיאגרמות ושומרים.
2. **מייצאים PNG חדש** של כל דיאגרמה. קובצי ה-JPG שבתיקייה מ-2.12 כבר לא עדכניים.
3. **מוודאים את מספר הקבוצה ואת השם המדויק.** הדוגמה בהנחיות היא `G05`, כלומר שתי ספרות, אבל הקובץ היום נקרא `G1_Assignment2.vpp`.
4. (אופציונלי) שלושת התיקונים מהפידבק האחרון: בדיקת session (TEST-07), אישור שריון רק למבקש, ו-`null` כפול ב-Sequence 2.


### 3. חלוקת עבודה בין 4 שותפים
| שותף | אחריות קוד מרכזית | בדיקות ואינטגרציה | חלק בתיעוד (באנגלית בלבד) |
| :--- | :--- | :--- | :--- |
| **שותף 1**<br>Database & Concurrency | • סקריפט ה-SQL של ההנחיות (`sql/crisissync_proto.sql`, כבר במאגר)<br>• `JdbcResourceDAO` (מממש את `ResourceDAO`, ב-`server.dao`) כולל פתיחת חיבור JDBC: שליפה ו-`UPDATE` עם Optimistic Locking (`WHERE equipment_id=? AND version=?`, ותוספת `AND status='Available'` **רק** כשהסטטוס החדש הוא `Reserved`)<br>• `ResourceControl` (ב-`server.control`): `getAllEquipment()`, `updateEquipmentStatus(...)` שמחזיר `true` לזוכה ו-`false` ל-Conflict (שגיאת DB נזרקת כ-RuntimeException). | בדיקות יחידה וסימולציית Race Condition (3 threads מעדכנים את פריט 101) + אינטגרציה מול השרת. | חלק ה-Database, ה-ERD ומנגנון ה-Concurrency ב-`ARCHITECTURE.md`. |
| **שותף 2**<br>OCSF+ Server & Logic | • `CrisisSyncServer` (יורש מ-`EnhancedServer`, ב-`server.control`)<br>• רישום handlers (`registerHandler`) ל-`GET_EQUIPMENT` ו-`UPDATE_EQUIPMENT` והאצלה ל-`ResourceControl` (לא ישירות ל-DAO)<br>• `getSessionManager().broadcast(MessageEnvelope.push(BROADCAST_UPDATE, ...))` + `MessageEnvelope.ok(...)` לזוכה; Unicast push של הרשימה העדכנית + `MessageEnvelope.conflict(...)` למפסיד<br>• ניהול לקוחות מחוברים: דריסת `onClientConnected(clientId, client)` ו-`onClientDisconnected(clientId, client, reason)` (ה-`EnhancedServer` כבר מטפל גם בניתוק פתאומי), שמירת IP/Host והעברת `clientId` ל-`ClientConnectionViewData`<br>• דיווח ל-`ServerMonitorView`. | בדיקת שרת מול `ResourceControl` עם `ResourceDAO` מדומה בזיכרון + `ServerMonitorView` מדומה שמדפיס לקונסול; הובלת אינטגרציית צד-שרת. | חלק ארכיטקטורת השרת והפרוטוקול ב-`ARCHITECTURE.md`. |
| **שותף 3**<br>Client UI & Client Control | • `LoginUI` (שדות IP ו-Port, **בלי localhost בקוד**)<br>• `LogisticsUI` (יורש מ-`JavaFxView`, מממש `InventoryView`): `TableView`, `ComboBox` סטטוס, שדה תחנה, הודעה ירוקה בהצלחה, Conflict Alert, רענון אוטומטי<br>• `ResourceClientControl` (ב-`client.control`): רישום `client.onPush(BROADCAST_UPDATE, ...)` בבנאי, שליחת `GET_EQUIPMENT`/`UPDATE_EQUIPMENT` דרך `client.sendRequest(...)` (`CompletableFuture<MessageEnvelope>`), המרת `Equipment` ל-`EquipmentRowViewData`, טיפול ב-`OK`/`CONFLICT`/`ERROR`/`IOException`<br>• כל עדכוני ה-UI בתוך `Platform.runLater(...)`. | עבודה ובדיקות מול `FakeCrisisSyncClient extends CrisisSyncClient` (בתיקיית הבדיקות, כולל קריאה ישירה ל-`handleMessageFromServer`) עד האינטגרציה, ואז חיבור ללקוח האמיתי. | חלק ה-Client UI / UX והסבר שימוש ב-`ARCHITECTURE.md` / `README.md`. |
| **שותף 4**<br>OCSF+ Client, Monitor UI & Packaging | • `CrisisSyncClient` (יורש מ-`EnhancedClient`, ב-`client.control`): `connectToServer` (בלי רישום כפול של `onPush` ובלי `isClientConnected`), שימוש ב-`setOnDisconnected` לטיפול בניתוק<br>• `ServerMonitorUI` (מממש `ServerMonitorView`): טבלת לקוחות מחוברים (כולל `clientId`), יומן חי, עם `Platform.runLater`<br>• `ServerLauncher` ו-`ClientLauncher` (ב-`server.boundary` / `client.boundary`)<br>• אריזת שני ה-JAR-ים עם maven-shade (כולל `braude-ocsf-plus` ו-MySQL Connector/J). | הובלת אינטגרציית צד-לקוח (`CrisisSyncClient` ↔ `ResourceClientControl`) + ניסוי בניית JAR מוקדם (עד 9.12–10.12). | ריכוז `SPRINT_BACKLOG.md` (כל אחד מעדכן את המשימות שלו) + הוראות Build & Run ב-`README.md`. |

#### נקודת התחלה במאגר (6.12)
- **השמות בקוד = השמות בדיאגרמת המחלקות.** לא מוסיפים ממשקים או מחלקות שלא מופיעים במודל.
- כבר קיימים ומתקמפלים: מודול `braude-ocsf-plus`, חבילת `common`, הממשקים `ResourceDAO`, `ServerMonitorView`, `InventoryView`, ה-ViewData, ו-`JavaFxView`.
- **שלדים עם חתימות סופיות** (הגוף זורק `UnsupportedOperationException` עד שהבעלים כותב אותו): `ResourceControl` (שותף 1), `CrisisSyncClient` (שותף 4), `ResourceClientControl` (שותף 3). לא משנים חתימה בלי לעדכן את כולם.
- **משוב בלקוח:** `showAlert("Success", msg, false)` מוצג ב-`LogisticsUI` כתווית ירוקה; `showAlert("Conflict", msg, true)` מוצג כ-Conflict Alert.
- כל אחד עובד בקבצים שלו בלבד, וכל stub/fake נכתב בתיקיית `src/test` של המודול שלו.

### עבודה משותפת לכולם (לא נספרת בחלוקה)
- **6.12 (היום):** ישיבת חוזה, הקמת GitHub ו-`.gitignore`, כתיבת ודחיפת `common` (שעה-שעתיים).
- **10.12:** יום אינטגרציה, שבו מחברים את 4 החלקים ובודקים בניית JAR ראשונית.
- **14.12:** חזרה גנרלית על 4 מחשבים, לפי תרחיש ההגנה.
- **15–16.12:** סבב "כל אחד מסביר את הקוד של האחרים". בהגנה **כל אחד** נבחן על כל הקוד ומבצע בו שינוי חי.
- **16.12 בערב:** הגשה. לא משאירים את זה לבוקר של 17.12.

## 4. לוח זמנים
| תאריך | מה קורה |
|---|---|
| 6.12 (היום) | ישיבת חוזה, מאגר GitHub, `.gitignore`, שלד פרויקטים ודחיפת חבילת `common` |
| 7–9.12 | כל אחד עובד על החלק שלו מול stubs; ב-9.12 שותף 4 מבצע ניסוי בניית JAR על שלד הפרויקט |
| 10.12 | אינטגרציה מלאה וסיום ספרינט 3 |
| 11–13.12 | תיקונים, ייצוא PNG, השלמת `ARCHITECTURE.md` ו-`SPRINT_BACKLOG.md` (באנגלית), בניית 2 קובצי ה-JAR |
| 14.12 | חזרה גנרלית על 4 מחשבים במעבדה |
| 15–16.12 | הסברים הדדיים, סגירת סטטוסים בספרינט, בניית `G<NN>_Assignment2.zip` והגשה |
| 17.12 (עד 08:30) | מועד הגשה אחרון || הגשה |
