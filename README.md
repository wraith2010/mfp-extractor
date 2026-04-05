# MyFitnessPal Health Export App

A simple Android app that reads your MyFitnessPal data (synced via Health Connect)
and exports it to CSV files for personal analysis.

## What This App Does

- Reads **nutrition data** (calories, protein, carbs, fat)
- Reads **exercise data** (type, calories burned, duration)
- Reads **weight records** over time
- Exports everything to **CSV files** you can open in Excel or Google Sheets

## How It Works

```
MyFitnessPal → syncs to → Health Connect → this app reads → CSV Export
```

---

## SETUP GUIDE (Step by Step for Beginners)

### Step 1: Install Required Software

1. **Download Android Studio** (free):
   https://developer.android.com/studio
2. Install it with default settings (this takes ~10-15 minutes)
3. During setup, accept all SDK licenses when prompted

### Step 2: Prepare Your Phone

1. **Enable Developer Options** on your Android phone:
   - Go to Settings → About Phone
   - Tap "Build Number" 7 times rapidly
   - You'll see "You are now a developer!"

2. **Enable USB Debugging**:
   - Go to Settings → Developer Options
   - Turn on "USB Debugging"

3. **Install Health Connect** (if not pre-installed):
   - Open Google Play Store
   - Search "Health Connect by Google"
   - Install it

4. **Connect MyFitnessPal to Health Connect**:
   - Open MyFitnessPal app
   - Go to Menu → Settings → Sharing & Privacy
   - Tap "Health Connect"
   - Enable all data types (Nutrition, Exercise, Weight)
   - Sync your data

### Step 3: Open This Project in Android Studio

1. Open Android Studio
2. Click "Open" (not "New Project")
3. Navigate to this `mfp-health-export` folder
4. Click "OK" and wait for Gradle sync to finish (~2-5 minutes first time)

### Step 4: Build & Install on Your Phone

1. Connect your phone to your computer via USB cable
2. When prompted on your phone, tap "Allow USB Debugging"
3. In Android Studio, your phone should appear in the device dropdown (top toolbar)
4. Click the green ▶ Play button
5. The app will install and open on your phone!

### Step 5: Use the App

1. Open "Health Export" app on your phone
2. Grant Health Connect permissions when prompted
3. Select a date range
4. Tap "Export to CSV"
5. Files are saved to your Downloads folder
6. Transfer CSV files to your computer for analysis!

---

## Exported CSV Files

The app creates 3 CSV files in your Downloads folder:

| File | Contents |
|------|----------|
| `nutrition_YYYY-MM-DD.csv` | Date, Calories, Protein(g), Carbs(g), Fat(g) |
| `exercise_YYYY-MM-DD.csv` | Date, Type, Duration(min), Calories Burned |
| `weight_YYYY-MM-DD.csv` | Date, Weight(kg) |

## Troubleshooting

- **"No data found"**: Make sure MyFitnessPal is synced to Health Connect
- **App won't install**: Make sure USB Debugging is enabled
- **Gradle sync fails**: Click File → Sync Project with Gradle Files
- **Health Connect not available**: Requires Android 14+ or Health Connect app from Play Store

## Requirements

- Android phone running Android 9 (API 28) or higher
- Health Connect app installed (built-in on Android 14+)
- MyFitnessPal connected to Health Connect
- Computer with Android Studio installed
