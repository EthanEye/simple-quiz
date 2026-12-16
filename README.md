# Quiz

A desktop quiz app for macOS and Windows, written entirely in Java (Swing, no libraries). It reads
JSON files of questions and turns them into a quiz:

- Multiple choice with one answer, or "select all that apply"
- Typed answers that ignore capitals and punctuation, with optional tolerance for small typos
- Optional hints, one or several per question, revealed one at a time
- Every answer is marked right or wrong immediately, with the correct answer and an optional explanation
- A results screen with your score, a review of what you missed, and "Retry Missed"

## Run

Needs Java 17 or newer (for example [Temurin](https://adoptium.net)).

- Double-click `Quiz.jar`, or run `java -jar Quiz.jar`.
- To start a quiz straight away: `java -jar Quiz.jar quizzes/cs462-midterm-2026.json`

The start screen lists every `.json` file in the `quizzes` folder next to `Quiz.jar`. Click one to
start it, or use **Choose Folder…** to list a different folder. You can also use **File > Open Quiz
Files…** or drag files onto the window. Opening several files at once combines them into one quiz.

Two quizzes are included: `cs462-midterm-2026.json` (all 40 midterm questions, with hints and
explanations) and `cs462-practice-typed.json` (typed-answer and select-all practice on the same
material).

## Build

| | Command | Result |
|---|---|---|
| macOS | `./build.sh` | `Quiz.jar` |
| Windows | `build.bat` | `Quiz.jar` |
| macOS, no Java needed to run | `./package.sh` | `dist/Quiz.app` |
| Windows, no Java needed to run | `package.bat` | `dist\Quiz\Quiz.exe` |

The package scripts use `jpackage` (part of the JDK) to bundle a small Java runtime, about 75 MB.
Run each one on the platform it builds for.

## Question files

```json
{
  "title": "Sample Quiz",
  "description": "Optional, shown on the start screen.",
  "questions": [
    {
      "question": "Which planet is known as the Red Planet?",
      "choices": ["Venus", "Mars", "Jupiter", "Saturn"],
      "answer": "Mars",
      "hint": "It's named after the Roman god of war.",
      "explanation": "Iron oxide (rust) on its surface makes it look red."
    },
    {
      "question": "Which of these are prime numbers?",
      "choices": ["2", "4", "7", "9"],
      "answer": ["2", "7"]
    },
    {
      "question": "Who wrote Romeo and Juliet?",
      "answer": "William Shakespeare",
      "accept": ["Shakespeare"],
      "hints": ["He was an English playwright.", "His initials are W.S."]
    }
  ]
}
```

| Field | Meaning |
|---|---|
| `question` | The question text. Required. |
| `choices` | Options for a multiple-choice question. Leave it out for a typed answer. |
| `answer` | Multiple choice: the correct choice's text (or its position, counting from 0). A list of several correct choices makes it "select all that apply". Typed answer: the expected answer, or a list of answers that all count. |
| `accept` | Optional. More typed answers to accept. |
| `hint` / `hints` | Optional. One hint, or a list revealed one at a time. |
| `explanation` | Optional. Shown after the question is answered and in the review. |
| `shuffle` | Optional. `false` keeps the choices in the written order. Choices like "All of the above" do this automatically. |
| `multiSelect` | Optional. `true` shows "select all that apply" even with one correct answer. |

Typed answers are compared ignoring capitals, spacing, accents, most punctuation, and a leading
"the", "a" or "an". Symbols that change meaning are kept, so `C++` is not `C`, `3.14` is not `314`,
`-5` is not `5`, and `1/4` is not `14`. `.5` counts as `0.5`. With **Accept small typos** on, one slip in a word of 6 or more letters still
counts (two in 12 or more), but never in answers that contain numbers.

Files may contain `//` comments and trailing commas, and a file can be a bare list of questions. If
a question has a mistake, such as an answer that matches none of the choices, the app skips that
question, tells you which one and why, and runs the rest. **Help > Question File Format** shows this
reference inside the app.

## Keyboard

| Key | Action |
|---|---|
| A–Z or 1–9 | Pick a choice |
| Up / Down | Move the selection |
| Enter | Submit, then go to the next question |
| ? | Show a hint (multiple choice) |
| Cmd/Ctrl + Shift + H | Show a hint (any question) |
| Cmd/Ctrl + O | Open quiz files |
| Cmd/Ctrl + R | Restart the quiz |

## Code

All source is in `src/quizapp`:

| File | Purpose |
|---|---|
| `QuizApp` | Entry point and platform setup |
| `MainWindow` | The window: screens, menus, opening files, drag and drop |
| `HomePanel`, `QuizPanel`, `ResultsPanel` | The three screens |
| `Json` | A small JSON parser |
| `QuizFile`, `Question`, `Quiz` | Reading and checking quiz files |
| `AnswerChecker` | Matching typed answers |
| `Session` | Question order, answers and score for one run |
| `ChoiceCard`, `RoundBox`, `WrapLabel`, `Column`, `ScrollColumn`, `HeightForWidth`, `Ui`, `Theme`, `Help` | UI building blocks and help text |
