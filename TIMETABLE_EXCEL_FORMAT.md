# Findly — Timetable Excel & PDF Import Guide

You can create or export your class timetable in **Microsoft Excel**, **Google Sheets**, or as a **PDF**, and upload or paste it directly into **Findly** to set up automatic belongings collection reminders when your classes start and end!

---

## 📊 Excel Rows and Columns Format

Copy and paste the table below into Microsoft Excel or Google Sheets (or use the included `demo_timetable.csv` / `demo_timetable.tsv`):

| Day | Subject | Classroom | Start Time | End Time | Belongings |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Monday** | **CSE226** | Room 34-601 | 09:00 AM | 10:00 AM | Bag, Laptop, Charger, Notebook |
| **Monday** | **CSE339** | Room 33-202 | 11:00 AM | 12:00 PM | Bag, Books, Notes, Pen Box |
| **Tuesday** | **CSE476** | Room 34-502 | 10:00 AM | 11:00 AM | Bag, Water Bottle, Keys, Laptop |
| **Wednesday** | **CSES001** | Lab 3 | 02:00 PM | 04:00 PM | Bag, Laptop, Mouse, ID Card, Notebook |
| **Thursday** | **INT315** | Room 38-301 | 01:00 PM | 02:00 PM | Bag, Water Bottle, Books, Keys |
| **Friday** | **PEVS10** | Room 36-104 | 09:00 AM | 10:00 AM | Bag, ID Card, Notebook, Glasses |

---

## 📋 Plain Text (TSV) to Copy Directly into Excel (Ctrl+V)

```tsv
Day	Subject	Classroom	Start Time	End Time	Belongings
Monday	CSE226	Room 34-601	09:00 AM	10:00 AM	Bag, Laptop, Charger, Notebook
Monday	CSE339	Room 33-202	11:00 AM	12:00 PM	Bag, Books, Notes, Pen Box
Tuesday	CSE476	Room 34-502	10:00 AM	11:00 AM	Bag, Water Bottle, Keys, Laptop
Wednesday	CSES001	Lab 3	02:00 PM	04:00 PM	Bag, Laptop, Mouse, ID Card, Notebook
Thursday	INT315	Room 38-301	01:00 PM	02:00 PM	Bag, Water Bottle, Books, Keys
Friday	PEVS10	Room 36-104	09:00 AM	10:00 AM	Bag, ID Card, Notebook, Glasses
```

---

## 🚀 How to Test in the App

1. Open **Findly** and go to **Timetable & Reminders** (from the Drawer or Home widget).
2. Tap the **Import** button in the top bar.
3. You have two options:
   * **Paste / Excel Tab:** Tap **"Load Demo Data"** to instantly load the demo subjects (`CSE226`, `CSE339`, `CSE476`, `CSES001`, `INT315`, `PEVS10`), or paste copied cells from Excel.
   * **Upload File Tab:** Tap **"Choose Document"** and select a PDF or CSV file (e.g., `demo_timetable.csv`).
4. Preview the detected classes and belongings in the live list.
5. Tap **"Import (6)"** to save all classes to your schedule and arm the automated alarms!
6. Test your alert immediately by tapping **"Test Now"** or **"In 5s"** at the top of the Timetable screen.
