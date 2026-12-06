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
2. **שרת (OCSF + JDBC):**
   - השרת מאזין על פורט, ופרטי ההתחברות ל-MySQL נמצאים **רק בו**.
   - שכבת DAO עם PreparedStatement מטפלת בפעולות:
     - שליפת כל הציוד (SELECT).
     - עדכון status ו-current_station_id, עם `last_status_update = NOW()`.
   - **מניעת Race Condition.** מומלצת אופציה א' (נעילה אופטימית), כי היא מתאימה למתודה `updateEquipmentStatusOptimistic(..., expectedVersion)` שכבר יש במודל:
     - השרת מריץ `UPDATE ... WHERE equipment_id=? AND status='Available' AND version=?`, ומעלה את `version` ב-1.
     - אם הפקודה מחזירה 1: העדכון הצליח, והשרת עושה `sendToAllClients`.
     - אם היא מחזירה 0: השרת שולח Conflict רק ללקוח שנכשל.
3. **ממשק השרת (JavaFX):**
   - טבלה של הלקוחות המחוברים: IP, Host Name וסטטוס CONNECTED/DISCONNECTED, שמתעדכנת מיד בניתוק.
   - יומן (TextArea) שמתעד כל בקשה, כל SELECT ו-UPDATE, מי זכה ומי נחסם.
4. **לקוח (JavaFX):**
   - **מסך כניסה** עם שדות IP ו-Port. **אסור לקבע localhost בקוד.**
   - **TableView של הציוד.** בחירת שורה, בחירת סטטוס מ-ComboBox (Available / Reserved / OutOfService), הזנת מספר תחנה ולחיצה על "עדכן".
   - **משוב:** הודעה ירוקה בהצלחה, ו-Conflict Alert בהתנגשות.
   - **עדכון אוטומטי:** הטבלה מתעדכנת מעצמה כשמגיע broadcast, בלי כפתור Refresh.
5. **שני קובצי JAR נפרדים:** `G<NN>_Prototype_Server.jar` ו-`G<NN>_Prototype_Client.jar`. הם נבנים על BellSoft Liberica **Full** JDK 25, שכולל את JavaFX, ומכילים את OCSF ו-MySQL Connector/J.
6. **תרגול של תרחיש ההגנה על 4 מחשבים:**
   1. חיבור וניתוק לקוח, ובדיקה שהסטטוס מתעדכן בשרת.
   2. פעולת READ.
   3. פעולת WRITE עם סנכרון חי, ובדיקה ב-Workbench.
   4. שלושה לקוחות מעדכנים את פריט 101 לתחנות שונות **באותו רגע**. רק אחד מצליח, השניים האחרים מקבלים Conflict, וכל המסכים מציגים את אותו מצב שיש ב-DB.

> **כדאי לקרוא לקוד באותם שמות כמו במודל:** CrisisSyncServer, CrisisSyncClient, ResourceClientControl, LogisticsUI, ServerMonitorUI, ResourceDAO, ProtocolMessage, MessageAction (GET_EQUIPMENT / UPDATE_EQUIPMENT), EquipmentRowViewData, ClientConnectionViewData. בהגנה בודקים את "ההתאמה בין UML לקוד".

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
החלוקה היא לפי **שכבות**, כך שכל אחד עובד בקבצים משלו, כותב קוד משמעותי להגנה, ומתעד את החלק שלו באנגלית מקצועית. כדי שאף אחד לא יחכה לאחר:
- **יום 1 (היום, 6.12), ישיבה משותפת של כשעה-שעתיים:** מקימים יחד את מאגר GitHub ו-`.gitignore`, קובעים את **החוזה**, וכותבים ודוחפים מיד את חבילת **`common`** (`ProtocolMessage`, `MessageAction`, `EquipmentRowViewData`, `ClientConnectionViewData` וחתימות הממשקים `EquipmentService` ו-`EquipmentView`):
  - **כלל Threads מחייב:** כל עדכון UI שמתבצע מתוך callbacks של OCSF (`handleMessageFromServer`, `clientConnected`, `clientDisconnected`) נעטף ב-`Platform.runLater(...)` בתוך `LogisticsUI` ו-`ServerMonitorUI`.
  - **כלל UPDATE ב-DB:** השאילתה משתמשת ב-`WHERE equipment_id=? AND version=?` למניעת Race Condition בכל עדכון, ומוסיפה `AND status='Available'` **רק** כאשר הסטטוס החדש שנשלח הוא `Reserved` (כדי לאפשר החזרת פריטים מ-`Reserved`/`OutOfService` ל-`Available`).
- **אחרי הישיבה כל אחד עובד לבד** מול **מימוש מדומה (stub)** של הצד השני, בלי לחכות לאף אחד.
- **ב-10.12 מתבצעת אינטגרציה מלאה.**

| | שותף/ה 1 – DB ו-Concurrency | שותף/ה 2 – שרת OCSF ולוגיקה | שותף/ה 3 – ממשק לקוח (UI) | שותף/ה 4 – לקוח OCSF, ממשק שרת ו-JAR |
|---|---|---|---|---|
| **אחריות קוד** | סקריפט `crisissync_proto.sql`, `ResourceDAO` (JDBC, `PreparedStatement`), נעילה אופטימית עם `version` (ותנאי `status='Available'` רק במעבר ל-`Reserved`), לוגיקת ההצלחה/Conflict בשרת (`EquipmentService`) | `CrisisSyncServer` (ניתוב `GET_EQUIPMENT`/`UPDATE_EQUIPMENT`, `sendToAllClients`, תשובת Conflict ישירה ללקוח שנכשל, אירועי `clientConnected`/`clientDisconnected` ל-`ServerMonitorUI`), וחיבור השרת ל-`EquipmentService` | `LoginUI` (שדות IP ו-Port, ללא `localhost` קשיח), `LogisticsUI` (`TableView`, `ComboBox`, שדה תחנה, הודעה ירוקה, Conflict Alert, רענון אוטומטי מ-broadcast), `ResourceClientControl` ועטיפת עדכוני UI ב-`Platform.runLater(...)` | `CrisisSyncClient` (חיבור לפי IP ו-Port, שליחה וקבלה מול השרת והעברה ל-`ResourceClientControl`), `ServerMonitorUI` (טבלת לקוחות מחוברים + יומן `TextArea` עם `Platform.runLater(...)`), וחיבורי אינטגרציה מול ה-UI |
| **בודק/ת לבד בעזרת** | בדיקות JUnit או `main` מול MySQL, כולל 3 threads שמעדכנים יחד את פריט 101 ועדכון חזרה ל-`Available` | הרצת `CrisisSyncServer` מול `EquipmentService` מדומה (stub) ולקוח בדיקה בסיסי | `CrisisSyncClient` / `ResourceClientControl` מדומה (stub) עם נתונים מקומיים וסימולציית broadcast/Conflict | `ServerMonitorUI` עם נתוני לקוחות מדומים, ובדיקת `CrisisSyncClient` מול שרת בדיקה/stub |
| **תיעוד (באנגלית) ובנייה** | `ARCHITECTURE.md` חלק 4 (הסבר ה-Race Condition) + עדכון משימותיו ב-`SPRINT_BACKLOG.md` | `ARCHITECTURE.md` חלק 3 (Design Patterns: Strategy ו-Simple Factory) + עדכון משימותיו ב-`SPRINT_BACKLOG.md` | ייצוא 6 תמונות PNG חדשות מ-Visual Paradigm 18.1, צילומי מסך של הלקוח ו-`ARCHITECTURE.md` חלק 2 | בניית 2 קובצי ה-JAR (כולל ניסוי בנייה מוקדם ב-9–10.12), ריכוז `SPRINT_BACKLOG.md` + `ARCHITECTURE.md` חלק 1, ו-ZIP ההגשה הסופי (בדיקת 5 הקבצים) |
| **תפקיד SCRUM (הצעה)** | – | Scrum Master (מרכז/ת את האינטגרציה) | – | Product Owner (אחראי/ת על ה-Backlog) |
| **הערכת שעות** | ~14 | ~14 | ~14 | ~14 |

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
