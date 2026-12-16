package quizapp;

import java.util.List;

/** The questions being studied, loaded from one or more files. */
record Quiz(String title, List<Question> questions) {

    /** Combines the questions of several successfully read files into one quiz. */
    static Quiz of(List<QuizFile> files) {
        List<QuizFile> usable = files.stream().filter(f -> f.error() == null).toList();
        List<Question> questions = usable.stream().flatMap(f -> f.questions().stream()).toList();
        String title;
        if (usable.size() == 1) {
            title = usable.get(0).title();
        } else if (usable.size() <= 3) {
            title = String.join(" + ", usable.stream().map(QuizFile::title).toList());
        } else {
            title = usable.get(0).title() + " + " + (usable.size() - 1) + " more";
        }
        return new Quiz(title, questions);
    }
}
