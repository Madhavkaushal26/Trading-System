# UI Developer Setup & Contribution Guide

## 👋 Welcome!

Your friend is taking over UI development. Here's the **exact step-by-step** to get started.

---

## 📦 Prerequisites Check

Before starting, ensure your friend has:

- [ ] **Node.js 18+** - Download from nodejs.org

  ```bash
  node --version  # Should show v18.x.x or higher
  npm --version   # Should show 9.x.x or higher
  ```

- [ ] **Angular CLI 17+**

  ```bash
  npm install -g @angular/cli@17
  ng version  # Verify installation
  ```

- [ ] **Git** (optional, for version control)
  ```bash
  git --version
  ```

---

## 🚀 Step 1: Download the Project

Get these files from you:

```
📁 FInal/
├── 📁 UI/
│   └── 📁 trading-ui/          ← The Angular project
├── 📄 UI_INTEGRATION_GUIDE.md   ← Architecture
├── 📄 UI_QUICK_REFERENCE.md    ← Code examples
└── 📄 JSON_PAYLOADS_AND_ARCHITECTURE.md ← Data formats
```

---

## 🏃 Step 2: Initial Setup (First Time Only)

```bash
# Navigate to UI directory
cd path/to/UI/trading-ui

# Install dependencies (takes 2-3 minutes)
npm install

# Verify installation
npm list | head -20
```

**If npm install fails**:

```bash
# Try clearing cache and reinstalling
npm cache clean --force
rm -rf node_modules
rm package-lock.json
npm install
```

---

## ✅ Step 3: Verify Backend Services Are Running

Before starting the UI, ensure these are running:

**Required Backend Services**:

| Service           | Port | Status   | Command                      |
| ----------------- | ---- | -------- | ---------------------------- | ----------- |
| Kafka Broker      | 9092 | Required | `docker ps                   | grep kafka` |
| WebSocket Gateway | 8085 | Required | `curl http://localhost:8085` |

**How to verify**:

```bash
# Terminal 1: Check if Kafka is running
docker ps | grep kafka

# Terminal 2: Check WebSocket gateway
curl http://localhost:8085

# Terminal 3: Check Kafka topics exist
kafka-topics --bootstrap-servers localhost:9092 --list
```

---

## 🎮 Step 4: Start the UI

```bash
# From UI/trading-ui directory
ng serve --open

# Or without auto-open
ng serve

# Then visit: http://localhost:4200
```

**Expected console output**:

```
° Your application is running here: http://localhost:4200
NG Live Development Server is listening on localhost:4200
```

---

## 🔍 Step 5: Verify Connection Works

1. **Open browser at** `http://localhost:4200`

2. **Open Developer Tools** (F12 or Cmd+Option+I)

3. **Go to Console tab** and look for messages like:

   ```
   [STOMP] CONNECT
   [STOMP] CONNECTED
   ```

4. **Go to Network tab** → Filter by "WS" (WebSocket)
   - Should see a connection to `localhost:8085/ws`
   - Status should be `101 Switching Protocols` ✅

---

## 📝 Step 6: Document Your Changes

Create a file `DEVELOPMENT_LOG.md` in the project root:

```markdown
# UI Development Log

## Date: [Today]

### Developer: [Your Friend's Name]

#### Changes Made:

- [ ] Feature/Component: Description
- [ ] Styling updates: Description
- [ ] Bug fixes: Description

#### Files Modified:

- `src/app/screens/live-order-blotter/live-order-blotter.component.html`
- `src/app/screens/live-order-blotter/live-order-blotter.component.css`

#### Testing:

- [ ] Tested in Chrome
- [ ] Tested on mobile view
- [ ] Verified data still flows correctly
- [ ] Checked console for errors

#### Notes:

- Any issues encountered
- Decisions made
- Questions for review
```

---

## 🎯 What Your Friend Should Work On

### Phase 1: Understand (Day 1)

- [ ] Read `UI_INTEGRATION_GUIDE.md`
- [ ] Read `UI_QUICK_REFERENCE.md`
- [ ] Study `JSON_PAYLOADS_AND_ARCHITECTURE.md`
- [ ] Run `ng serve` and see trades/options flowing
- [ ] Inspect elements in DevTools

### Phase 2: Experiment (Day 1-2)

- [ ] Modify CSS in `live-order-blotter.component.css`
- [ ] Edit HTML in `live-order-blotter.component.html`
- [ ] See changes reflect in real-time (hot reload!)
- [ ] Add a new component or screen

### Phase 3: Implement (Day 2+)

- [ ] Improve UI styling
- [ ] Add charts/graphs
- [ ] Improve responsive design
- [ ] Add search/filter functionality
- [ ] Add animations

---

## 📂 Project Structure Explained

```
UI/trading-ui/
│
├── 📁 src/
│   ├── 📁 app/
│   │   ├── 📁 core/
│   │   │   ├── 📁 models/
│   │   │   │   ├── trade-event.model.ts         ← TradeEvent interface
│   │   │   │   └── option-price-event.model.ts  ← OptionPriceEvent interface
│   │   │   │
│   │   │   └── 📁 services/
│   │   │       ├── market-feed.service.ts       ← ⚠️ DO NOT MODIFY
│   │   │       ├── order-store.service.ts       ← Can modify
│   │   │       └── api-client.service.ts        ← Can modify
│   │   │
│   │   ├── 📁 screens/                          ← ✅ MODIFY FREELY
│   │   │   ├── 📁 live-order-blotter/
│   │   │   │   ├── live-order-blotter.component.ts
│   │   │   │   ├── live-order-blotter.component.html
│   │   │   │   └── live-order-blotter.component.css
│   │   │   │
│   │   │   ├── 📁 options-pricing/
│   │   │   │   ├── options-pricing.component.ts
│   │   │   │   ├── options-pricing.component.html
│   │   │   │   └── options-pricing.component.css
│   │   │   │
│   │   │   └── 📁 analytics/
│   │   │       ├── analytics.component.ts
│   │   │       ├── analytics.component.html
│   │   │       └── analytics.component.css
│   │   │
│   │   ├── app.component.ts                     ← ✅ Can modify
│   │   ├── app.component.html                   ← ✅ Can modify
│   │   ├── app.routes.ts                        ← Route definitions
│   │   └── app.config.ts                        ← Global config
│   │
│   ├── 📁 assets/                               ← Images, fonts, icons
│   ├── index.html                               ← Main HTML file
│   └── styles.css                               ← Global styles
│
├── angular.json                                 ← Angular build config
├── package.json                                 ← Dependencies
├── tsconfig.json                                ← TypeScript config
└── README.md
```

---

## 🔧 Common Development Tasks

### Task 1: Modify Component Styling

**Goal**: Change button color in Live Order Blotter

**Steps**:

1. Open `src/app/screens/live-order-blotter/live-order-blotter.component.css`

2. Find the button styling:

   ```css
   .clear-button {
     background-color: #f44336; /* Red */
     color: white;
     padding: 10px 20px;
     border: none;
     border-radius: 4px;
     cursor: pointer;
   }
   ```

3. Change color:

   ```css
   .clear-button {
     background-color: #4caf50; /* Green */
     color: white;
     padding: 10px 20px;
     border: none;
     border-radius: 4px;
     cursor: pointer;
   }
   ```

4. Save file

5. Browser automatically refreshes (hot reload!) ✅

### Task 2: Add a New Display Column

**Goal**: Show trade duration in seconds

**Steps**:

1. Open `live-order-blotter.component.ts`

2. Add a method to calculate duration:

   ```typescript
   calculateDuration(eventTime: string): number {
     const tradeTime = new Date(eventTime).getTime();
     const now = Date.now();
     return Math.round((now - tradeTime) / 1000);  // seconds
   }
   ```

3. Open `live-order-blotter.component.html`

4. Add new column:

   ```html
   <th>Duration (s)</th>
   ```

5. Add cell in table row:

   ```html
   <td>{{ calculateDuration(trade.eventTime) }}</td>
   ```

6. Add CSS for styling:

   ```css
   .duration {
     color: #666;
     font-size: 0.9em;
   }
   ```

7. Save and view in browser ✅

### Task 3: Add Dark Mode Toggle

**Steps**:

1. Add toggle to `app.component.html`:

   ```html
   <div class="theme-toggle">
     <button (click)="toggleDarkMode()">🌙 Dark Mode</button>
   </div>
   ```

2. Add to `app.component.ts`:

   ```typescript
   isDarkMode = false;

   toggleDarkMode() {
     this.isDarkMode = !this.isDarkMode;
     document.body.classList.toggle('dark-mode');
   }
   ```

3. Add to `styles.css`:

   ```css
   body.dark-mode {
     background-color: #1e1e1e;
     color: #ffffff;
   }

   body.dark-mode .table {
     background-color: #2d2d2d;
     color: #ffffff;
   }
   ```

4. Save and test ✅

---

## 🐛 Debugging Guide

### Issue 1: Hot reload not working

**Solution**:

```bash
# Kill Angular server
Ctrl+C

# Clear cache
npm cache clean --force

# Restart
ng serve
```

### Issue 2: TypeScript compilation error

**Solution**:

- Check Angular and TypeScript versions match
- Look at error message in terminal
- Common fix:
  ```bash
  npm install --save-dev @angular/compiler@17
  ```

### Issue 3: Styles not applying

**Solution**:

1. Hard refresh browser (Ctrl+Shift+R or Cmd+Shift+R)
2. Check CSS class names are correct
3. Check CSS file is linked in component `@Component` decorator

### Issue 4: Data not showing

**Solution**:

1. Check DevTools Console (F12) for errors
2. Check Network tab → WS filter
3. Verify WebSocket is connected
4. Check backend services are running

---

## 📤 Submitting Changes Back to You

### Option 1: Email

```
📧 Subject: Trading UI Updates - v1.0

Attached Files:
- Updated UI folder (entire UI/trading-ui/)
- DEVELOPMENT_LOG.md (what was changed)
- Screenshot of new UI
```

### Option 2: Git (If you use Git)

```bash
git clone <your-repo>
cd trading-ui
git checkout -b feature/ui-improvements
# Make changes...
git add .
git commit -m "Improved UI: added dark mode, new charts, better styling"
git push origin feature/ui-improvements
# Create Pull Request on GitHub
```

### Option 3: Simple Folder Share

```
📁 trading-ui-updated/
├── src/
├── package.json
├── angular.json
└── DEVELOPMENT_LOG.md  ← Include this!
```

---

## 📋 Quality Checklist Before Submitting

- [ ] All files are properly formatted (run `ng lint`)
- [ ] No console errors (F12 → Console tab is clean)
- [ ] WebSocket still connects correctly
- [ ] Trades and options still display
- [ ] Responsive design works on mobile
- [ ] Styling looks professional
- [ ] DEVELOPMENT_LOG.md is updated
- [ ] No modifications to `market-feed.service.ts`
- [ ] Code is readable and commented
- [ ] All screenshots are included

---

## 🚀 Building for Production

When ready to deploy:

```bash
# Build optimized bundle
ng build --configuration=production

# Output in: dist/trading-ui/

# To test production build locally:
npx http-server dist/trading-ui/ -p 4200
```

---

## 📚 Learning Resources

- **Angular Official Docs**: https://angular.io
- **TypeScript Handbook**: https://www.typescriptlang.org/docs/
- **CSS Reference**: https://developer.mozilla.org/en-US/docs/Web/CSS/
- **WebSocket/STOMP**: https://stomp.github.io/
- **RxJS (Observables)**: https://rxjs.dev/

---

## 💬 Getting Help

### If your friend gets stuck:

1. **Check the error message** in browser console
2. **Search the message** on StackOverflow or Google
3. **Check the docs** in UI_INTEGRATION_GUIDE.md
4. **Ask you** (provide error + what they were trying to do)

### When asking for help, provide:

```
My Issue:
- What I was trying to do: ...
- What happened: ...
- Error message: ...
- File and line number: ...
- What I tried: ...
```

---

## ✨ Tips for Success

1. **Start simple** - Change a button color first
2. **Use Chrome DevTools** - Learn to inspect elements
3. **Read error messages carefully** - They usually explain the issue
4. **Take screenshots** - Show progress to stakeholders
5. **Commit frequently** - If using Git, commit after each feature
6. **Test on mobile** - Responsive design matters
7. **Keep performance in mind** - Limit trades array to 100 items
8. **Document changes** - Future you will thank present you

---

## 🎓 Next Steps for Your Friend

**Week 1**:

- Understand architecture
- Get comfortable with Angular basics
- Make small CSS changes
- Verify everything works

**Week 2**:

- Add new components
- Improve existing UI
- Create custom styling
- Test thoroughly

**Week 3+**:

- Advanced features (charts, animations, etc.)
- Performance optimization
- Responsive design polish
- User experience improvements

---

## 📞 Quick Support Reference

Save this for quick reference:

```
❓ Error: "Cannot connect to WebSocket"
→ Check: WebSocket gateway running on port 8085

❓ Error: "No trades showing"
→ Check: Kafka broker running, trades being published

❓ Hot reload not working
→ Solution: Kill `ng serve`, clear cache, restart

❓ TypeScript errors
→ Solution: `npm install --save-dev @angular/compiler@17`

❓ Styling not applying
→ Solution: Hard refresh (Ctrl+Shift+R), check class names

❓ Performance issues
→ Solution: Limit trades array with `slice(-100)`
```

---

**Good luck! 🚀 You've got this!**

---

Last Updated: April 14, 2026
Next Release: v1.1
