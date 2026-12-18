# DriveBill v1.0.0 — Native Kotlin + Jetpack Compose

Production-ready Android billing, stock inventory, UPI auto-payment, WhatsApp auto-PDF, and Google Drive auto-sync app with a Multi-Color 3D Claymorphism UI.

## Key Capabilities
- **Google Login & Auto-Sync (`DriveBill_Drive/`)**: Automatically creates a visible `DriveBill_Drive/` folder in Google Drive containing `database.json`, `Invoices/` (PDFs), and `Attachments/` (product photos & shop logo). Syncs automatically in the background across phones and PCs with offline queue support.
- **Direct Google Drive Data Cleaner**: Clean old PDFs, pictures, or wipe/reset the entire `DriveBill_Drive/` folder directly from inside the app with double confirmation.
- **With Image & No Image Stock Maintenance**: Add products with Drive-synced photos or fast no-image colorful clay tags, purchase/selling prices (auto Net Profit calculation), GST rates, units, low-stock alerts, and auto stock deduction/restoration.
- **3-Step Live Billing (Normal + GST)**: Switch between Normal Bill and GST Invoice (CGST+SGST / IGST), generate exact-amount **Dynamic UPI QR**, auto-detect incoming UPI payments via `NotificationListenerService`, play Voice Soundbox confirmation, and auto-send the PDF bill directly to the customer's WhatsApp.
- **Customizable PDF Engine**: Toggle Shop Logo & Name, Address & GSTIN, Product Images inside PDF rows, and UPI Paid Stamp — or switch to **Plain Bill (Cash Memo)** mode with one tap.

## Google Drive API Setup (Use Your Existing Google Cloud Project)
1. Open your existing Google Cloud Console project (the same one used in AURA OS) where **Google Drive API** is already enabled.
2. Go to **APIs & Services -> Credentials -> Create Credentials -> OAuth Client ID -> Android**.
3. Enter Package Name `com.drivebill.app` and your APK signing **SHA-1** fingerprint.
4. Build via GitHub Actions (`.github/workflows/build.yml`) or `gradle assembleDebug` / `gradle assembleRelease`.
