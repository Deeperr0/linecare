# Mistakes the AI made

Only things that really happened.

| What was wrong | How it was caught | Fix |
| --- | --- | --- |
| It installed two indirect packages that were 0 and 3 days old. Stolen npm packages are often only found after days. | I asked whether the packages were safe. Checking publish dates showed it. | Older versions, install scripts turned off, and a rule: nothing newer than a week. |
| All tests were green, but none of them opened the real page. A missing page would have been deployed. | Talking through what each test really looks at. | `HomePageTest`, and later the browser tests. |
| "Assign" chose Filling line 1 even if the problem was on another line. A follow-up could have been saved for the wrong line. | Looking at screenshots. All tests were green. | The line has to be chosen. |
| The stops table made the whole page too wide on a phone. | A script that measured the page width while taking screenshots. It also showed that the first fix didn't work. | The hidden text for screen readers stuck out of the table. It now stays inside, and a browser test checks the width. |
| After closing a dialog with Escape, keyboard users started again at the top of the page. | The same script printed where the focus was. | The dialog closes before it is removed, and a browser test checks the focus. |
| A JSON setting was written for an older version of the library, so the app didn't start. | The first test run. | The setting's new name. |
| The browser tests never closed their windows. The old pages kept asking the server, and a later test failed on a busy laptop. | The full run failed. The recording of the failed test showed the old pages. | Every test closes its windows. No longer waiting times. |
| The first design worked but looked basic. The AI had read "clean" as "plain". | I said so after seeing it. | A new overview, causes page and sign-in page. |
| The new overview said "stopped" for up to 5 seconds after the demo line was running again. | Looking at a screenshot where two parts of the page disagreed. | The overview asks again as soon as the demo line changes. |
| The second design still looked like a demo page: huge headline, little information. | I said so after seeing it. | A third version, based on real tools seen in a browser. The drawn machines stayed. |
| In the third design a style rule for all buttons gave every stop on the timeline the same width, so 4 minutes looked as long as 24. | Looking at a screenshot. All page tests were green. | The rule no longer applies to the timeline, and a browser test compares the widths. |
| The first three colour suggestions were the same white page with another accent colour, and the logos were simple shapes in a box. | I said they looked like the default for AI. | New sets where the menu, page, charts and machines belong together. I chose from pictures before the app changed. |
