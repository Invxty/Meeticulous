<p align="center">
  <img src="https://github.com/user-attachments/assets/2c2937b9-05ec-4d12-ab4b-39b5995692cc" alt="Meeticulous - your pocket-sized event companion" width="100%">
</p>

<p align="center">
  <i>An Android event companion for attendees and organizers<br>Join. Plan. Connect.</i>
</p>

<div align="center">

![Kotlin](https://img.shields.io/badge/Kotlin-B46A72?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-7d8c5c?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![Material 3](https://img.shields.io/badge/Material_3-2D3A47?style=for-the-badge&logo=materialdesign&logoColor=white)
![Firebase Auth](https://img.shields.io/badge/Firebase_Auth-B46A72?style=for-the-badge&logo=firebase&logoColor=white)
![Firestore](https://img.shields.io/badge/Cloud_Firestore-7d8c5c?style=for-the-badge&logo=firebase&logoColor=white)
![FCM](https://img.shields.io/badge/Push-Cloud_Messaging-2D3A47?style=for-the-badge&logo=firebase&logoColor=white)

![Platform](https://img.shields.io/badge/Platform-Android_8.0+-6f8299?style=flat-square&logo=android&logoColor=white)
![Architecture](https://img.shields.io/badge/Architecture-MVVM-6f8299?style=flat-square)
![Gradle](https://img.shields.io/badge/Gradle-6f8299?style=flat-square&logo=gradle&logoColor=white)
![Android Studio](https://img.shields.io/badge/Android_Studio-6f8299?style=flat-square&logo=androidstudio&logoColor=white)
![QR](https://img.shields.io/badge/QR-ZXing-6f8299?style=flat-square)
![Roles](https://img.shields.io/badge/Roles-Attendee_%26_Organizer-F7C8D3?style=flat-square&labelColor=B46A72)

<br>

</div>

<img src="docs/divider.svg" width="100%" alt="">

# 📖 About Meeticulous

> *Meet + meticulous.* Every event, neatly in order.

**Meeticulous** is an **Android event companion app** for attendees and organizers. Join an event with a code, follow the program, get announcements the moment they are posted, and connect with other participants through QR-based digital cards, all wrapped in a warm, handcrafted **bullet-journal** look.

It is built in **Kotlin** with **Jetpack Compose** for the interface, while **Firebase** (Authentication and Cloud Firestore) provides secure sign-in and real-time data storage.

Small communities, student organizations, seminars, and volunteer groups often juggle schedules in chat threads and spreadsheets, and attendees miss sessions or updates. Meeticulous puts **the schedule, announcements, push notifications, and networking** in one friendly place, with **two sides in a single install**.

<table>
<tr>
<td width="50%">

### 🙋 For Attendees

- 🎟️ **Join** events using a code
- 🗓️ **Follow** the program and build *My Program*
- 🔔 **Get notified** with push notifications and alerts
- 🤝 **Connect** by scanning QR digital cards
- 👤 **Personalize** your profile and photo

</td>
<td width="50%">

### 🎤 For Organizers

- 🛠️ **Create** events with date, time and venue
- 📋 **Build** the schedule activity by activity
- 📣 **Post** announcements to everyone who joined
- 🧑‍🤝‍🧑 **Invite** co-organizers with an admin code
- 📊 **Monitor** what is happening now and what is next

</td>
</tr>
</table>

### 🎯 Why it matters

Events run better when everyone knows what is happening and when. Meeticulous gives small organizations an organized, reliable way to run events and keep people informed, so that nobody misses a session or an update.

<img src="docs/divider.svg" width="100%" alt="">

# ✨ Features

Meeticulous brings the whole event experience, from joining to networking, into one pocket-sized app.

| | Feature | What it does |
|:---:|---|---|
| 🔐 | **Accounts & Dual Roles** | Sign up with name, email and password, verify your email, then choose the **Attendee** or **Organizer** side. Your choice is remembered on the device. |
| 🎟️ | **Join with Codes** | Every event has a short join code. Organizers can regenerate it any time, and the old code stops working for new attendees. |
| 🧑‍🤝‍🧑 | **Admin Codes** | A separate admin code lets trusted co-organizers help manage an event. Attendees can never read it. |
| 🗓️ | **Program & Schedule** | Activities with title, time, venue, speaker and description, automatically labeled **Upcoming**, **Ongoing** or **Completed**. |
| ⭐ | **My Program** | Attendees pick the sessions they plan to attend and build a personal schedule. |
| ⚠️ | **Conflict Detection** | Overlapping sessions are flagged. Back-to-back sessions are not treated as conflicts. |
| 🔔 | **Push Notifications** | Attendees are notified on their phone through **Firebase Cloud Messaging**. |
| 📣 | **Announcements & Alerts** | A rich-text composer (bold, bullet and numbered lists) for organizers. Attendees get a merged alerts feed with read and unread tracking. |
| 🧹 | **Private Delete** | Deleting an alert only hides it for that user. The organizer's original post is never touched. |
| 🤝 | **QR Connect** | A personal QR card (vCard) with a built-in scanner. Scanned contacts are saved to your connections with quick links to their socials. |
| 👤 | **Profile** | Name, username, social handles, and a drag-and-pinch circular photo cropper, with a guard against unsaved changes. |
| 🛠️ | **Event Management** | Create events (no past dates), edit the program with live validation, and view a filterable schedule across all your events. |
| 🛡️ | **Server-side Security** | Firestore Security Rules decide who can read or change what, for creators, admins, members and signed-in users. |
| 🎨 | **Journal Theme** | Vanilla paper, blush and sage tones, dotted grids and pinned notices make event details friendly to read. |

<details>
<summary><b>🔎 Feature details</b></summary>
<br>

#### 🔐 Authentication & Dual Roles
Accounts are handled through Firebase Authentication. Users sign up with their name, email, and password, then confirm their email on a verification screen before entering the app. On the sign-in screen, users choose which side of the app to enter, and the choice is remembered on the device.
- **Attendee:** joins events, follows the program, reads alerts, and connects with others.
- **Organizer:** creates and manages events, schedules activities, and posts announcements.
- **Email verification:** new accounts must verify their email, and the app re-checks automatically every few seconds.
- **Password reset:** request a reset link straight from the sign-in screen.

#### 🎟️ Join Events with Codes
Every event is protected by a short join code generated by the organizer. Once an attendee joins, the event appears across their dashboard, program, and alerts.
- **User event code:** lets attendees join an event.
- **Admin event code:** lets trusted co-organizers help manage an event, stored separately so attendees can never read it.
- **Event switching:** users who joined several events can switch between them.

#### 🗓️ Program & Schedule
The Program tab shows an event's activities, each with a title, time, venue, speaker, and description. Statuses are refreshed continuously so users always know what is happening now.
- **Status tracking:** activities are labeled Upcoming, Ongoing, or Completed.
- **My Program:** attendees pick the sessions they plan to attend.
- **Conflict detection:** selected activities that overlap in time are flagged, while back-to-back sessions are not.
- **Filter & sort:** organizers can filter their combined schedule by event, date, and status.

#### 📣 Announcements & Alerts
Organizers post announcements to everyone who joined an event, optionally tied to a specific activity. Each attendee manages their own copy in the Alerts screen.
- **Rich text composer:** supports **bold**, bullet lists, and numbered lists.
- **Read / unread:** each attendee tracks which alerts they have read.
- **Private delete:** deleting an alert only hides it for that user.
- **Multi-event feed:** alerts from all joined events are merged into one list.

#### 🤝 QR Connect
Each attendee has a personal QR code that holds a digital contact card (vCard). Scanning another attendee's code saves them to a personal list of connections.
- **My QR card:** shows the user's name, username, photo, and QR code.
- **Built-in scanner:** uses the camera to scan other attendees' codes, locked to portrait.
- **Social links:** supports LinkedIn, Instagram, Facebook, and GitHub, and builds safe `http(s)` links only.
- **Connections:** saved scans are stored under the user's own profile.

#### 👤 Profile Management
- **Photo cropper:** drag and pinch to frame a circular profile photo.
- **Account security:** changing email or password asks for the current password first.
- **Unsaved changes guard:** a confirmation dialog appears when leaving the profile with pending edits.

#### 🛠️ Event Management (Organizers)
- **Create event:** name, date, start and end time, and venue are required, while organizer name and description are optional. Events cannot be scheduled in the past.
- **Program editor:** add, edit, and delete activities, with live scheduling validation.
- **Organizer dashboard:** shows how many events are handled, what is happening right now, and the nearest upcoming event.
- **Co-organizers:** admins who joined with the admin code are listed, and only the event creator can remove them.

#### 🛡️ Firestore Security Rules
Access control is enforced on the server through `firestore.rules`, not just in the app.
- **Role-aware access:** separate permissions for creators, admins, members, and signed-in users.
- **Code validation:** joining requires a valid code that points to the matching event.
- **Per-user data:** personal program, alert state, and joined events are readable only by their owner.

</details>

<img src="docs/divider.svg" width="100%" alt="">

# 🛠️ How It Works

| | Step | 🙋 Attendee | 🎤 Organizer |
|:---:|---|---|---|
| 🕵️ | **Sign in & verify** | Choose the Attendee side, sign up with your name, email and password, and confirm your email. The app unlocks automatically. Forgot your password? Request a reset link from the sign-in form. | Choose the Organizer side, sign up, and confirm your email. A reset link is available from the sign-in form. |
| 🏠 | **Home** | Event details as a pinned notice on a bulletin board, plus a notebook-style list of joined events. | Events handled, activities happening now, and the nearest upcoming event with its program. |
| 🎟️ | **Events** *(calendar button)* | Enter a join code to join an event, or switch between joined events. | Create an event, open an existing one, or join as a co-organizer with an admin code. |
| 🗓️ | **Program** | Browse the schedule, add sessions to *My Program*, and see clashes at a glance. | View the schedule across all owned events, then open one to edit its program. |
| 🔔 | **Alerts** *(bell button)* | Read, select and clear alerts, and receive push notifications. | Compose announcements for an event and review the ones already sent. |
| 🤝 | **Connect** | Show your QR card or scan someone else's. | *(Attendee feature)* |
| 👤 | **Profile** | Edit your details and photo, then sign out when you are done. | Edit your details and photo, then sign out when you are done. |

<img src="docs/divider.svg" width="100%" alt="">

# 🎨 Design & Usability

Meeticulous is designed to feel like a **bullet journal for your event**: calm, tidy, and easy to scan. Every screen shares the same visual language and gives clear feedback.

### 🖌️ The Palette

| Color | Name | Hex | Used for |
|:---:|---|---|---|
| ![](https://img.shields.io/badge/%20%20%20%20%20%20-FFF7E6?style=flat-square) | **Vanilla Cream** | `#FFF7E6` | Paper backgrounds and cards |
| ![](https://img.shields.io/badge/%20%20%20%20%20%20-F7C8D3?style=flat-square) | **Blush Petal** | `#F7C8D3` | Soft highlights and notes |
| ![](https://img.shields.io/badge/%20%20%20%20%20%20-B46A72?style=flat-square) | **Rosewood** | `#B46A72` | Headings, borders and accents |
| ![](https://img.shields.io/badge/%20%20%20%20%20%20-A8B58A?style=flat-square) | **Sage Leaf** | `#A8B58A` | Stitched lines and positive states |
| ![](https://img.shields.io/badge/%20%20%20%20%20%20-A9B7C6?style=flat-square) | **Misty Sky** | `#A9B7C6` | Dotted grids and secondary notes |
| ![](https://img.shields.io/badge/%20%20%20%20%20%20-2D3A47?style=flat-square) | **Midnight Lagoon** | `#2D3A47` | Body text and contrast |

### 📐 Design Focus

| Screen | Design focus |
|---|---|
| 🔐 **Sign In** | A clear Attendee / Organizer choice and guided email verification |
| 🏠 **Home** | Pinned-notice and notebook styling that puts the key event details first |
| 🎟️ **Events** | One simple action to join, create, or switch events |
| 🗓️ **Program** | Status labels and conflict warnings that make a busy schedule easy to scan |
| 🔔 **Alerts** | Read and unread states with a single merged feed across events |
| 🤝 **Connect** | A scannable QR card and a built-in scanner, locked to portrait for ease of use |
| 👤 **Profile** | Familiar editing with confirmation before losing unsaved changes |

<img src="docs/divider.svg" width="100%" alt="">

# 🏗️ System Architecture

Meeticulous follows a **Client + Backend-as-a-Service** model. Compose screens observe state exposed by ViewModels, and the ViewModels read and write directly to Firebase. Security Rules act as the server-side gatekeeper for every request.

**Meeticulous as a mobile system**

| | Concern | How Meeticulous handles it |
|:---:|---|---|
| 📱 | **Client** | Native Android app with a Jetpack Compose navigation host |
| 🧠 | **State** | MVVM: ViewModels expose read-only `StateFlow` to the UI |
| 🔐 | **Accounts** | Firebase Authentication with email verification and password reset |
| 💾 | **Data** | Cloud Firestore with real-time updates |
| 🛡️ | **Access control** | Firestore Security Rules for creators, admins, members and signed-in users |
| 🔔 | **Notifications** | Firebase Cloud Messaging push notifications |
| 📷 | **QR** | ZXing for the scanner, vCard for the digital card |
| 📦 | **Distribution** | Debug APK built with Android Studio and installed on the phone |

**App layering:** `Data models → ViewModels → Compose screens`

### 🧰 Tech Stack

| Layer | Technology | Used for |
|---|---|---|
| **Language** | Kotlin 2.4.10 | All app logic, ViewModels, and UI code |
| **UI** | Jetpack Compose (BOM 2026.02.01), Material 3, Material Icons | Declarative screens and the custom journal theme |
| **Navigation** | Navigation Compose 2.8.5 | Moving between tabs and screens |
| **Architecture** | MVVM with Lifecycle ViewModel and StateFlow | Holding and exposing screen state |
| **Auth** | Firebase Authentication 25.0.0 | Sign up, sign in, email verification, and password reset |
| **Database** | Cloud Firestore 27.1.0 | Events, programs, announcements, and profiles, with real-time updates |
| **Security** | Firestore Security Rules | Server-side, role-aware access control |
| **Push** | Firebase Cloud Messaging 26.0.1 | Push notifications to attendees |
| **Storage** | Firebase Cloud Storage 23.0.0 | File storage support |
| **QR Code** | ZXing Android Embedded 4.3.0 | Generating and scanning attendee QR cards |
| **Images** | AndroidX ExifInterface 1.4.2 | Correct photo orientation in the profile cropper |
| **Build** | Android Gradle Plugin 9.5.1, Gradle (Kotlin DSL), Google Services plugin 4.5.0 | Building and packaging the app |
| **Platform** | Android 8.0+ (Min SDK 26, Target SDK 37) | Supported devices |

#### 📂 How the project is organized

Meeticulous is a single-module Android project (`app`) that follows an **MVVM** pattern. The `data` package holds the plain models, the `viewmodel` package holds the state and Firebase logic, and the `ui` package holds the Jetpack Compose screens. The UI is divided into `user` (attendee) and `organizer` screens, which share one navigation shell. The details below cover the project structure, the data and ViewModels, the user interface, and the Firebase data model.

<details>
<summary><b>📁 Project structure</b></summary>

<pre>
Meeticulous/
│
├── 📁 docs/                       # README graphics
│
├── 📁 app/
│   │
│   ├── 📁 src/
│   │   ├── 📁 main/
│   │   │   │
│   │   │   ├── 📁 java/com/example/meeticulous/
│   │   │   │   │
│   │   │   │   ├── 📁 data/
│   │   │   │   │   ├── EventActivity.kt
│   │   │   │   │   ├── EventAnnouncement.kt
│   │   │   │   │   └── EventInfo.kt
│   │   │   │   │
│   │   │   │   ├── 📁 viewmodel/
│   │   │   │   │   ├── AdminCodeViewModel.kt
│   │   │   │   │   ├── AdminJoinViewModel.kt
│   │   │   │   │   ├── AlertsViewModel.kt
│   │   │   │   │   ├── AuthViewModel.kt
│   │   │   │   │   ├── CreateEventViewModel.kt
│   │   │   │   │   ├── EventCodeViewModel.kt
│   │   │   │   │   ├── EventListViewModel.kt
│   │   │   │   │   ├── EventProgramViewModel.kt
│   │   │   │   │   ├── HomeViewModel.kt
│   │   │   │   │   ├── JoinViewModel.kt
│   │   │   │   │   ├── OrganizerAnnouncementViewModel.kt
│   │   │   │   │   ├── OrganizerProgramViewModel.kt
│   │   │   │   │   ├── OrganizersViewModel.kt
│   │   │   │   │   ├── ProfileViewModel.kt
│   │   │   │   │   ├── ProgramViewModel.kt
│   │   │   │   │   ├── QRViewModel.kt
│   │   │   │   │   └── SessionState.kt
│   │   │   │   │
│   │   │   │   ├── 📁 ui/
│   │   │   │   │   ├── 📁 user/
│   │   │   │   │   │   ├── AlertScreen.kt
│   │   │   │   │   │   ├── AnnouncementEdit.kt
│   │   │   │   │   │   ├── AnnouncementText.kt
│   │   │   │   │   │   ├── DashboardScreen.kt
│   │   │   │   │   │   ├── ModeScreen.kt
│   │   │   │   │   │   ├── ProfileScreen.kt
│   │   │   │   │   │   ├── ProgramScreen.kt
│   │   │   │   │   │   └── QRScreen.kt
│   │   │   │   │   │
│   │   │   │   │   ├── 📁 organizer/
│   │   │   │   │   │   ├── CreateEventScreen.kt
│   │   │   │   │   │   ├── ManageEventContent.kt
│   │   │   │   │   │   ├── OrganizerAnnouncementScreen.kt
│   │   │   │   │   │   ├── OrganizerDashboardScreen.kt
│   │   │   │   │   │   ├── OrganizerEventScreen.kt
│   │   │   │   │   │   ├── OrganizerProfileScreen.kt
│   │   │   │   │   │   └── OrganizerProgramScreen.kt
│   │   │   │   │   │
│   │   │   │   │   ├── 📁 theme/
│   │   │   │   │   │   ├── Color.kt
│   │   │   │   │   │   ├── Theme.kt
│   │   │   │   │   │   └── Type.kt
│   │   │   │   │   │
│   │   │   │   │   ├── MeeticulousApp.kt
│   │   │   │   │   ├── SignInScreen.kt
│   │   │   │   │   └── VerifyEmailScreen.kt
│   │   │   │   │
│   │   │   │   └── MainActivity.kt
│   │   │   │
│   │   │   ├── 📁 res/
│   │   │   │   ├── 📁 drawable/
│   │   │   │   ├── 📁 mipmap-*/
│   │   │   │   ├── 📁 values/
│   │   │   │   │   ├── colors.xml
│   │   │   │   │   ├── strings.xml
│   │   │   │   │   └── themes.xml
│   │   │   │   └── 📁 xml/
│   │   │   │
│   │   │   └── 📄 AndroidManifest.xml
│   │   │
│   │   ├── 📁 test/
│   │   └── 📁 androidTest/
│   │
│   └── 📄 build.gradle.kts
│
├── 📁 gradle/
│   └── libs.versions.toml
│
├── 📄 firestore.rules
├── 📄 build.gradle.kts
├── 📄 settings.gradle.kts
├── 📄 gradle.properties
└── 📄 README.md
</pre>
</details>

<details>
<summary><b>📦 Data & ViewModels</b></summary>
<br>

The data and ViewModel packages hold the information model and the logic that talks to Firebase.

**Data models** are plain Kotlin data classes that map directly to Firestore documents.

| File | Purpose |
|---|---|
| `EventInfo.kt` | An event's name, description, date, venue, times, join code, and organizer ID |
| `EventActivity.kt` | A single program item with title, times, venue, speaker, and description |
| `EventAnnouncement.kt` | An announcement with title, message, timestamp, and event ID |

**ViewModels** each own the state of one feature and expose it to the UI.

| File | Purpose |
|---|---|
| `AuthViewModel.kt` | Sign in, sign up, email verification, and password reset |
| `SessionState.kt` | Remembers whether the user is on the attendee or organizer side |
| `EventListViewModel.kt` / `HomeViewModel.kt` | Joined events and dashboard data |
| `JoinViewModel.kt` / `AdminJoinViewModel.kt` | Redeem user and admin codes |
| `EventCodeViewModel.kt` / `AdminCodeViewModel.kt` | Generate and replace codes |
| `CreateEventViewModel.kt` | Validates and saves new events |
| `ProgramViewModel.kt` / `EventProgramViewModel.kt` / `OrganizerProgramViewModel.kt` | Read and edit schedules, including scheduling rules |
| `AlertsViewModel.kt` / `OrganizerAnnouncementViewModel.kt` | Read, post, and manage announcements |
| `OrganizersViewModel.kt` | Lists and removes co-organizers |
| `ProfileViewModel.kt` | Profile details and photo |
| `QRViewModel.kt` | vCard encoding and decoding, and saved connections |

</details>

<details>
<summary><b>🖼️ User interface (Jetpack Compose)</b></summary>
<br>

The UI is built entirely with Jetpack Compose and Material 3, wrapped in a custom "journal" theme.

| Area | Files |
|---|---|
| 🧭 **App shell** | `MainActivity.kt` (entry point and saved side) · `MeeticulousApp.kt` (navigation host, top bar, bottom tabs: Home, Program, Connect, Profile; organizers see the same shell without Connect) · `SignInScreen.kt` · `VerifyEmailScreen.kt` |
| 🙋 **Attendee** (`ui/user`) | `DashboardScreen.kt` (bulletin board and event list) · `ProgramScreen.kt` (schedule, My Program, conflicts) · `AlertScreen.kt` (alerts feed) · `QRScreen.kt` (QR card, scanner, connections) · `ProfileScreen.kt` (editor and photo cropper) · `ModeScreen.kt` (join with a code) |
| 🎤 **Organizer** (`ui/organizer`) | `OrganizerDashboardScreen.kt` · `CreateEventScreen.kt` · `ManageEventContent.kt` (codes, co-organizers, program editor) · `OrganizerProgramScreen.kt` · `OrganizerAnnouncementScreen.kt` · `OrganizerProfileScreen.kt` · `OrganizerEventScreen.kt` |
| 🎨 **Theme** | `Color.kt` (the six-color palette) · `Theme.kt` · `Type.kt` |

</details>

<details>
<summary><b>🔥 Firebase data model</b></summary>
<br>

Meeticulous uses the following Cloud Firestore structure. Access to each path is controlled by `firestore.rules`.

```
events/{eventId}
 ├── members/{userId}          ← attendees who joined
 └── admins/{userId}           ← co-organizers

eventCodes/{code}              ← { eventId, organizerId }
adminCodes/{code}              ← { eventId, organizerId }
activities/{activityId}        ← schedule items, linked by eventId
announcements/{announcementId} ← posts, linked by eventId

profiles/{userId}
 └── connections/{connectionId}

users/{userId}
 ├── joinedEvents/{eventId}
 ├── myProgram/{activityId}
 └── alertState/{announcementId}
```

</details>

<img src="docs/divider.svg" width="100%" alt="">

# 🖥️ System Requirements

To make sure **Meeticulous** installs and runs smoothly, please refer to the following specifications.

| | Requirement | Minimum | Recommended |
|:---:|---|---|---|
| ⚙️ | **Processor** | Quad-core 2.0 GHz | Octa-core 2.5 GHz+ |
| 🐏 | **RAM** | 4 GB | 8 GB+ |
| 💿 | **Storage** | 500 MB (for the APK file) | 500 MB |
| ⭐ | **Display** | 1280 x 800 | 1920 x 1080 |
| 🤖 | **Android** | 8.0 (Oreo) | 8.0 or higher |
| 🌐 | **Network** | Internet connection | Stable Wi-Fi or mobile data |

<img src="docs/divider.svg" width="100%" alt="">

# 🌱 Future Enhancements

Meeticulous already delivers push notifications. To make it even better for real-world events, these are the next steps:

| | Idea | What it would add |
|:---:|---|---|
| ⏰ | **Session Reminders** | Notify attendees shortly before the sessions in their *My Program*, building on the existing push notifications. |
| ✅ | **QR Check-In** | Let organizers scan attendee QR codes at the door for faster registration and attendance tracking. |
| 📊 | **Event Analytics** | Show organizers attendee counts, most-selected sessions, and announcement reach. |
| 🍏 | **iOS Version** | Bring Meeticulous to iPhone users. |

<img src="docs/divider.svg" width="100%" alt="">

<a id="the-developers"></a>
# 👥 The Developers

From first sketch to first event, meet the people behind Meeticulous.

<table>
<tr>
<td align="center" width="33%">
<a href="https://github.com/Invxty"><img src="https://github.com/Invxty.png?size=110" width="110" alt="John Nathaniel F. Abrigo"></a><br>
<b>John Nathaniel F. Abrigo</b><br>
<a href="https://github.com/Invxty">@Invxty</a><br>
<sub>👑 Project Lead &amp; Backend Developer</sub>
</td>
<td align="center" width="33%">
<a href="https://github.com/danirchvs"><img src="https://avatars.githubusercontent.com/u/191433397?v=4" width="110" alt="Danielle A. Balilla"></a><br>
<b>Danielle A. Balilla</b><br>
<a href="https://github.com/danirchvs">@danirchvs</a><br>
<sub>🎨 Mobile App Developer (UI/UX)</sub>
</td>
<td align="center" width="33%">
<a href="https://github.com/rexanthonyyy"><img src="https://github.com/rexanthonyyy.png?size=110" width="110" alt="Rex Anthony C. Castillano"></a><br>
<b>Rex Anthony C. Castillano</b><br>
<a href="https://github.com/rexanthonyyy">@rexanthonyyy</a><br>
<sub>🗄️ Database Developer &amp; Documentation Specialist</sub>
</td>
</tr>
</table>

<img src="docs/divider.svg" width="100%" alt="">

# 🌸 Acknowledgment

We thank everyone who partake in developing this mobile application.

<br>

<div align="center">

<i>Made with Android Studio.</i>
<br><br>
<b>Join. Plan. Connect.</b> 🗓️

</div>
