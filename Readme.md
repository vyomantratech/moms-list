# Mom's List

[Open the Android project](android/) · [MainActivity.java](android/app/src/main/java/com/vyomantra/momslist/MainActivity.java) · [Debug builds and phone previews](https://github.com/Roobin251/Mom-s-list/actions/workflows/moms-debug.yml)

**Family preview · v0.3.0**

[Founder’s icon folder](android/app/src/main/assets/product-icons/) · [Product and filename list](android/app/src/main/assets/product-icons/icon-manifest.csv) · [Supabase setup and testing](android/README.md)

This version adds required sign-in, editable personal and household baskets, one-use sharing links, saved trips, dark mode and photo comments. It uses scheduled notifications and a catalogue of 4,024 generic entries including variants. Google sign-in and email delivery depend on provider settings. Read the preview limits before testing with family.

From a successful Android debug run, download **MomsList-debug** and extract `app-debug.apk`. **Phone-screens** contains emulator screenshots. Debug builds can have different signing keys. Share a copy of any important list before uninstalling an earlier build, as uninstalling removes local data.

## Family edition · agreed scope

A product of Vyomantra Technologies. This is the development plan following the v0.2 prototype. See the Android folder for build instructions and tested capabilities.

| Area | Product decisions |
| --- | --- |
| Accounts | Require email/password or Google sign-in. No guest mode. Support profile pictures and offline use after login. |
| Groups | Members can invite by default. Admins can restrict invitations. Share the active list, track who picked items and notify shoppers about changes. |
| Direct sharing | Send an import link through WhatsApp. Recipients can save a copy without joining a household. |
| Shopping | Include comments, reference photos and deletable local trip history. Keep budgeting and voice input for later. |
| Catalogue | Aim for 4,000+ generic Indian products across 40+ categories. Keep custom entry available. Use one common placeholder until the founder supplies artwork by filename. |
| Languages | English, Tamil, Hindi, Kannada, Telugu and Malayalam, in that order. |
| Design | Light and dark themes, a branded welcome screen and the four rotating quotes. |
| Backend | Supabase for accounts and shared data. Device-only history does not follow users between phones. |

Never commit private credentials, signing keys or account data. Google sign-in and background notifications require configured providers.

---

<details>
<summary>Original planning document (historical)</summary>

## Product Planning & Technical Specification

**Company:** Vyomantra Technologies  
**Project Lead:** Roobin S.  
**Designation:** Head of Project Management  
**Date:** 22 December 2026  
**Document Version:** 1.0  
**Status:** Planning and Discussion

---

## 1. Project Overview

Mom's List is a lightweight grocery and household shopping
application designed to simplify everyday shopping for
Indian families.

The application should be intuitive enough for users of
all age groups, including people with limited technical
experience.

### Primary Objectives

- Simplify grocery list creation.
- Reduce forgotten shopping items.
- Support everyday Indian household requirements.
- Provide offline functionality.
- Enable family collaboration in future releases.
- Deliver a professional and accessible user experience.

---

## 2. Existing Prototype

The founders' original concept includes the following
functionality.

- Grocery item entry
- Quantity specification
- Measurement unit selection
- Quick-add grocery suggestions
- Purchased item tracking
- Shopping progress indicator
- Clear purchased items
- Clear entire list

The application should preserve the simplicity of the
original concept while improving usability and design.

---

## 3. Version 1.0 — Proposed Features

### 3.1 Grocery Management

- Add grocery items.
- Edit existing items.
- Delete individual items.
- Mark items as purchased.
- Restore purchased items.
- Detect duplicate entries.
- Support decimal quantities.

### 3.2 Supported Measurement Units

- Kilograms (kg)
- Grams (g)
- Litres (L)
- Millilitres (ml)
- Pieces
- Packets
- Dozen
- Bottles
- Boxes

### 3.3 Grocery Categories

- Vegetables
- Fruits
- Dairy products
- Rice and grains
- Pulses
- Spices
- Cooking essentials
- Snacks
- Beverages
- Personal care
- Household essentials
- Others

### 3.4 Quick Additions

Provide frequently purchased grocery suggestions.

- Rice
- Wheat atta
- Sugar
- Salt
- Toor dal
- Cooking oil
- Milk
- Onion
- Potato
- Tomato
- Tea powder
- Bread
- Soap
- Detergent

Suggestions can gradually adapt to shopping history.

### 3.5 Multiple Shopping Lists

Users can maintain separate lists for different purposes.

- Daily groceries
- Weekly shopping
- Monthly groceries
- Festival shopping
- Household essentials
- Custom lists

### 3.6 Shopping History

- Save completed shopping trips.
- View previous lists.
- Reuse previous shopping lists.
- Record completion dates.

### 3.7 Additional Features

- Offline functionality
- Shopping progress indicator
- WhatsApp sharing
- English and Tamil language support
- Light and dark themes
- Undo accidental deletion
- Confirmation before clearing entire lists
- Automatic local data saving

---

## 4. Version 2.0 — Future Enhancements

### 4.1 Family Collaboration

- Create family groups.
- Invite family members.
- Share shopping lists.
- Synchronise changes in real time.
- Display purchased items across devices.
- Handle simultaneous updates.

### 4.2 Voice Recognition

Allow users to add grocery items through voice commands.

Example input

"Add two kilograms of rice and one litre of milk."

Expected result

- Rice — 2 kg
- Milk — 1 L

Users should review recognised items before saving.

### 4.3 Budget Management

- Shopping budget allocation
- Individual item pricing
- Automatic total calculation
- Remaining budget indicator
- Monthly expense tracking
- Spending analytics

### 4.4 Recurring Purchases

- Daily essentials
- Weekly purchases
- Monthly groceries
- Custom recurring reminders

### 4.5 Personalised Recommendations

Use previous shopping behaviour to suggest frequently
purchased and potentially forgotten items.

---

## 5. Technology Stack

### 5.1 Development Options

| Technology | Advantages |
| --- | --- |
| Kotlin + Compose | Native Android experience |
| Flutter + Dart | Android and iOS support |
| React Native | JavaScript ecosystem |
| Java + XML | Familiar development environment |

### 5.2 Recommended Architecture

| Component | Technology |
| --- | --- |
| Programming language | Kotlin |
| UI framework | Jetpack Compose |
| Design system | Material 3 |
| Architecture | MVVM |
| Local database | Room |
| Preferences | DataStore |
| Dependency injection | Hilt, if needed |
| Cloud database | Firebase Firestore |
| Authentication | Firebase Authentication |
| Version control | GitHub |
| UI/UX design | Figma |
| Development IDE | Android Studio |
| Distribution | Google Play Store |

Firebase services are proposed for future cloud-enabled
features and are optional for the initial offline release.

### 5.3 Architecture Principles

- Offline-first development
- Separation of UI and business logic
- Repository pattern
- Reusable UI components
- Modular feature development
- Maintainable codebase
- Future cloud integration support

---

## 6. UI/UX Design Guidelines

### 6.1 Design Philosophy

The application should feel warm, welcoming, modern
and familiar.

The interface should prioritise simplicity, readability
and one-handed operation.

### 6.2 Proposed Colour Palette

| Element | Colour | Hex Code |
| --- | --- | --- |
| Primary | Forest Green | #286044 |
| Secondary | Sage Green | #DDEBDD |
| Background | Warm Ivory | #FBFAF5 |
| Accent | Honey Gold | #D99A32 |
| Cards | White | #FFFFFF |
| Typography | Charcoal | #202B24 |
| Destructive actions | Soft Red | #C94B4B |

### 6.3 Typography

Suggested font families

- Poppins
- Nunito Sans
- Inter
- Noto Sans Tamil

Use a distinctive handwritten style for the application
wordmark and readable typography throughout the interface.

### 6.4 Visual Elements

- Rounded corners
- Consistent grocery icons
- Custom illustrations
- Subtle shadows
- Smooth transitions
- Optional haptic feedback
- Animated progress indicators
- Friendly empty states
- Consistent spacing
- Accessible colour contrast
- Large touch targets

### 6.5 User Experience

- No mandatory registration for offline use.
- Minimal steps to add groceries.
- Easy access to frequently used actions.
- Avoid intrusive advertisements.
- Support system font scaling.
- Provide undo functionality.
- Protect destructive actions from accidental taps.

---

## 7. Application Screens

### 7.1 Home Screen

- Application branding
- Current shopping list
- Shopping progress
- Grocery item entry
- Quantity selector
- Unit selector
- Quick-add suggestions
- Active items
- Purchased items
- Sharing options

### 7.2 My Lists

- Create new list
- Rename existing list
- Duplicate list
- Delete list
- Switch between lists

### 7.3 Shopping History

- Previous shopping trips
- Completion dates
- Purchased items
- Reuse previous lists

### 7.4 Settings

- Language selection
- Theme preferences
- Haptic feedback
- Data management
- Privacy policy
- About application
- Application version
- Developer information

---

## 8. Branding

**Application Name:** Mom's List

**Proposed Publisher:** Vyomantra Technologies

### Suggested Taglines

1. Never forget what Mom said.
2. Made for every Indian home.
3. Little lists. Happier homes.
4. Everything Mom needs, remembered.

### Recommended Tagline

> Never forget what Mom said.

---

## 9. Proposed Development Roadmap

### Phase 1 — Requirement Analysis

- Finalise application scope.
- Identify target users.
- Confirm technology stack.
- Finalise feature priorities.

### Phase 2 — UI/UX Design

- Create wireframes.
- Design application logo.
- Establish design system.
- Develop interactive prototype.
- Review designs with founders.

### Phase 3 — Development

- Configure project architecture.
- Implement local database.
- Develop grocery management.
- Build application screens.
- Implement preferences and localisation.

### Phase 4 — Testing

- Functional testing
- Offline testing
- Performance testing
- Accessibility testing
- Device compatibility testing
- User acceptance testing

### Phase 5 — Deployment

- Prepare application icon.
- Prepare Play Store screenshots.
- Write application description.
- Prepare privacy policy.
- Complete applicable Play Console declarations.
- Conduct internal testing.
- Complete applicable release requirements.
- Publish production release.

### Phase 6 — Maintenance

- Monitor crashes.
- Collect user feedback.
- Resolve reported issues.
- Improve application performance.
- Plan future feature releases.

---

## 10. Decisions Pending Founder Discussion

- [ ] Android only or cross-platform development?
- [ ] Kotlin, Flutter, React Native or Java?
- [ ] Offline-only or cloud-enabled application?
- [ ] Family sharing in Version 1.0?
- [ ] Supported regional languages?
- [ ] Free, advertisement-supported or premium model?
- [ ] Retain existing branding or redesign completely?
- [ ] Finalise development budget.
- [ ] Confirm development deadline.
- [ ] Confirm testing and release schedule.
- [ ] Establish long-term product roadmap.

---

## 11. Project Vision

Mom's List should become a dependable everyday household
utility that makes grocery shopping easier for individuals
and families.

The initial release should establish a strong foundation
through simplicity, reliability and accessibility.

Future versions can expand into family collaboration,
household expense management and intelligent shopping
assistance based on actual user demand.

---

**Prepared for Vyomantra Technologies**

**Project Management and Product Planning**

*Draft for internal discussion and approval.*

</details>
