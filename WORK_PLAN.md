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
| שותף | אחריות קוד מרכזית | בדיקות ואינטגרציה | חלק בתיעוד (באנגלית בלבד) |
| :--- | :--- | :--- | :--- |
| **שותף 1**<br>Database & Concurrency | • סכמת MySQL + נתוני דוגמה (`schema.sql`)<br>• ניהול חיבורים (`DBConnection`)<br>• שכבת ה-DAO (`EquipmentDAO`): שליפות, סינון ו-`UPDATE` עם Optimistic Locking (`WHERE equipment_id=? AND version=?`, ותוספת `AND status='Available'` **רק** כשהסטטוס החדש הוא `Reserved`). | בדיקות יחידה וסימולציית Race Condition (שני עדכונים מקביליים על אותו פריט) + אינטגרציה מול השרת. | חלק ה-Database, ה-ERD ומנגנון ה-Concurrency ב-`ARCHITECTURE.md`. |
| **שותף 2**<br>OCSF Server & Logic | • מימוש `LogisticsServer` (יורש מ-`AbstractServer`)<br>• ניתוב הודעות (`ProtocolMessage`) לשכבת ה-DAO<br>• טיפול בשגיאות, ניהול לקוחות מחוברים, שידור עדכונים (Broadcast) והעברת אירועים ל-`ServerMonitorUI`. | בדיקת שרת מול DAO אמיתי (או Stub בהתחלה) + הובלת אינטגרציית צד-שרת. | חלק ארכיטקטורת השרת והפרוטוקול ב-`ARCHITECTURE.md`. |
| **שותף 3**<br>Client UI (`LogisticsUI`) | • ממשק הלקוח המלא ב-JavaFX (`TableView`, חיפוש/סינון, פעולות שריון/שחרור/עדכון סטטוס, חלונות `Alert` במקרה של התנגשות גרסאות)<br>• עטיפת כל עדכוני ה-UI ב-`Platform.runLater(...)`. | עבודה ובדיקות מול Stub של `LogisticsClient` עד האינטגרציה, ואז חיבור ללקוח האמיתי. | חלק ה-Client UI / UX והסבר שימוש ב-`ARCHITECTURE.md` / `README.md`. |
| **שותף 4**<br>OCSF Client, Monitor UI & Packaging | • מימוש `LogisticsClient` (יורש מ-`AbstractClient`) + ממשק Callbacks ל-`LogisticsUI`<br>• ממשק `ServerMonitorUI` ב-JavaFX (לוג חי, לקוחות מחוברים, הפעלה/עצירה של השרת עם `Platform.runLater`)<br>• אריזת שני ה-JAR-ים (Client + Server כולל JavaFX, OCSF ו-MySQL Connector/J). | הובלת אינטגרציית צד-לקוח (`LogisticsClient` ↔ `LogisticsUI`) + ניסוי בניית JAR מוקדם (עד 9.12–10.12). | ריכוז `SPRINT_BACKLOG.md` (כל אחד מעדכן את המשימות שלו) + הוראות Build & Run ב-`README.md`. |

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
