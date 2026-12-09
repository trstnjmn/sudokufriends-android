package de.sudokufriends.android.content

data class Lesson(
    val id: String,
    val title: String,
    val summary: String,
    val body: String,
    val tags: List<String> = emptyList(),
)

object Lessons {
    val all: List<Lesson> = listOf(
        Lesson(
            id = "basics",
            title = "Grundregeln des Sudoku",
            summary = "Die drei Regeln, die jedes Rätsel beherrschen.",
            body = "Ein klassisches Sudoku hat ein 9×9-Raster, das in neun 3×3-Blöcke unterteilt ist. " +
                "Ziel ist es, alle leeren Zellen mit den Zahlen 1 bis 9 zu füllen. " +
                "In jeder Zeile, jeder Spalte und jedem Block darf jede Zahl genau einmal vorkommen.\n\n" +
                "Vorgegebene Zahlen bleiben unverändert und dienen als Ausgangspunkt. " +
                "Wenn in Zeile 5 schon eine 4 steht, darfst du in dieser Zeile keine weitere 4 eintragen.\n\n" +
                "Prüfe eine mögliche Zahl immer gegen Zeile, Spalte und Block gleichzeitig. " +
                "Notiere dir Kandidaten in kleinen Bleistiftnotizen, solange du dir noch nicht sicher bist.",
            tags = listOf("Grundlagen", "Einstieg"),
        ),
        Lesson(
            id = "naked-single",
            title = "Naked Single",
            summary = "Wenn für eine Zelle nur noch eine Zahl übrig bleibt.",
            body = "Als Naked Single bezeichnet man eine Zelle, für die nur noch eine einzige Zahl infrage kommt. " +
                "Streiche dafür alle Zahlen, die bereits in derselben Zeile, Spalte oder im selben Block stehen.\n\n" +
                "Wenn in Zeile 5 nur noch die 7 fehlt, kannst du die 7 direkt in die offene Zelle eintragen. " +
                "Auch wenn eine Zelle nach dem Streichen nur noch die 3 übrig lässt, ist die 3 zwingend richtig.\n\n" +
                "Diese Technik ist der schnellste Einstieg in jedes Rätsel. " +
                "Suche erneut nach Singles, sobald du eine Zahl gesetzt hast.",
            tags = listOf("Grundlagen", "Technik"),
        ),
        Lesson(
            id = "hidden-single",
            title = "Hidden Single",
            summary = "Eine Zahl, die in einer Einheit nur noch einen Platz hat.",
            body = "Beim Hidden Single steht eine Zahl in einer Zeile, Spalte oder einem Block nur noch an einer einzigen Position. " +
                "Anders als beim Naked Single können in dieser Zelle noch weitere Kandidaten möglich sein.\n\n" +
                "Schau dir zum Beispiel den linken oberen Block an: Wenn die 8 dort nur in Zeile 2, Spalte 3 untergebracht werden kann, gehört sie genau dorthin. " +
                "Die anderen Kandidaten dieser Zelle werden später durch andere Regeln ausgeschlossen.\n\n" +
                "Arbeite systematisch von 1 bis 9 und prüfe jede Einheit einzeln. " +
                "Kontrolliere nacheinander alle Zeilen, dann alle Spalten und schließlich alle Blöcke. " +
                "Hidden Singles kommen auch in schweren Rätseln noch häufig vor.",
            tags = listOf("Grundlagen", "Technik"),
        ),
        Lesson(
            id = "naked-pair",
            title = "Naked Pair & Hidden Pair",
            summary = "Zwei Zahlen, die sich auf zwei Zellen festlegen.",
            body = "Ein Naked Pair liegt vor, wenn zwei Zellen derselben Einheit genau dieselben zwei Kandidaten enthalten. " +
                "Dann müssen diese beiden Zahlen auf genau diese zwei Zellen verteilt werden.\n\n" +
                "Stehen in Zeile 3 nur in zwei Zellen die Kandidaten 5 und 8, kannst du 5 und 8 aus allen anderen Zellen der Zeile streichen. " +
                "Das funktioniert genauso in Spalten und in 3×3-Blöcken.\n\n" +
                "Ein Hidden Pair ist schwerer zu entdecken: Zwei Zahlen kommen in einer Einheit nur in genau zwei Zellen vor. " +
                "Gehören die 2 und die 6 nur in zwei bestimmte Zellen, darfst du dort alle anderen Kandidaten löschen. " +
                "Die beiden Zahlen müssen in den Zellen nicht schon als einzige Kandidaten stehen.\n\n" +
                "Kombiniere beide Techniken mit deinen Notizen, um neue Singles freizulegen.",
            tags = listOf("Fortgeschritten", "Paare"),
        ),
        Lesson(
            id = "pointing-pair",
            title = "Pointing Pair",
            summary = "Wenn Kandidaten in einem Block auf eine Linie zeigen.",
            body = "Beim Pointing Pair betrachtest du einen Block und eine Zahl, die dort nur in einer einzigen Zeile oder Spalte stehen kann. " +
                "Dann kann diese Zahl in der betreffenden Zeile oder Spalte außerhalb des Blocks nicht mehr vorkommen.\n\n" +
                "Wenn die 6 im linken oberen Block nur in Zeile 2 möglich ist, streiche die 6 aus allen freien Zellen der Zeile 2 außerhalb des Blocks. " +
                "Der Block braucht die 6 zwingend, und in Zeile 2 ist sie nur innerhalb des Blocks unterzubringen.\n\n" +
                "Diese Technik heißt auch Box/Line Claiming. " +
                "Prüfe systematisch jeden Block auf Zahlen, die sich auf eine Linie konzentrieren. " +
                "Kontrolliere danach die betroffenen Zeilen und Spalten auf neue Kandidaten.",
            tags = listOf("Fortgeschritten", "Blöcke"),
        ),
        Lesson(
            id = "box-line-reduction",
            title = "Box/Line Reduction",
            summary = "Das Gegenstück zum Pointing Pair, von der Linie aus gedacht.",
            body = "Box/Line Reduction ist das Gegenstück zum Pointing Pair. " +
                "Hier schaust du von einer Zeile oder Spalte in die Blöcke hinein.\n\n" +
                "Wenn eine Zahl in einer Zeile nur innerhalb eines einzigen Blocks stehen kann, darfst du sie aus den übrigen Zellen dieses Blocks entfernen. " +
                "Kommt die 4 in Zeile 7 nur in den Spalten 1 bis 3 vor, streiche die 4 aus den anderen freien Zellen des unteren linken Blocks.\n\n" +
                "Die Begründung ist dieselbe wie beim Pointing Pair, nur die Blickrichtung ist umgedreht. " +
                "Diese Reduktion schafft oft neue Naked oder Hidden Singles. " +
                "Übe beide Varianten abwechselnd, bis du sie auf einen Blick erkennst.",
            tags = listOf("Fortgeschritten", "Blöcke"),
        ),
        Lesson(
            id = "x-wing",
            title = "X-Wing",
            summary = "Ein Rechteck aus zwei Zeilen und zwei Spalten.",
            body = "Das X-Wing ist eine fortgeschrittene Technik über zwei Zeilen und zwei Spalten. " +
                "Wenn eine Zahl in zwei Zeilen jeweils nur in denselben zwei Spalten stehen kann, entsteht ein Rechteck.\n\n" +
                "Angenommen die 5 steht in Zeile 2 und in Zeile 6 jeweils nur in Spalte 3 oder Spalte 8. " +
                "Dann kannst du die 5 aus allen anderen Zellen der Spalten 3 und 8 streichen. " +
                "Egal, wie das Rechteck aufgelöst wird: Jede der beiden Spalten enthält am Ende eine 5.\n\n" +
                "Das Muster funktioniert auch umgedreht mit zwei Spalten und zwei Zeilen. " +
                "Suche zuerst nach Zahlen, die in einer Zeile genau zwei mögliche Positionen haben.",
            tags = listOf("Experte", "Muster"),
        ),
        Lesson(
            id = "killer-basics",
            title = "Killer Sudoku Grundlagen",
            summary = "Summen, Käfige und die Regel gegen Doppelungen.",
            body = "Beim Killer Sudoku kommen Käfige hinzu, die durch gepunktete Linien begrenzt sind. " +
                "Die Zahlen innerhalb eines Käfigs müssen genau die angegebene Summe ergeben. " +
                "Zusätzlich darf innerhalb eines Käfigs keine Zahl doppelt vorkommen.\n\n" +
                "Ein Käfig mit zwei Zellen und der Summe 3 enthält nur die 1 und die 2. " +
                "Ein Dreier-Käfig mit Summe 6 ist immer die Kombination 1, 2 und 3.\n\n" +
                "Die üblichen Sudoku-Regeln gelten weiterhin, also prüfe weiterhin Zeilen, Spalten und Blöcke. " +
                "Kombiniere die Summen mehrerer Käfige, um zum Beispiel eine fehlende 7 in einem Block zu finden.",
            tags = listOf("Killer", "Grundlagen"),
        ),
        Lesson(
            id = "big-16",
            title = "16×16 Sudoku",
            summary = "Mit 16 Werten und 4×4-Blöcken wird alles größer, aber nicht schwerer.",
            body = "Die 16×16-Variante nutzt ein Raster mit 16 Zeilen, 16 Spalten und 16 Blöcken zu je 4×4 Feldern. " +
                "Statt nur der Zahlen 1 bis 9 werden die Werte 1 bis 16 verwendet. " +
                "In unserer App stehen die Werte 10 bis 16 für die Buchstaben A bis G.\n\n" +
                "Die Regeln bleiben unverändert: Jede Zahl oder jeder Buchstabe kommt pro Zeile, Spalte und Block genau einmal vor. " +
                "Wenn in Zeile 5 der Wert B fehlt, trage B in die passende Zelle ein.\n\n" +
                "Wegen der vielen Kandidaten sind Bleistiftnotizen hier besonders wichtig. " +
                "Beginne mit Blöcken, in denen schon viele Werte vorgegeben sind.",
            tags = listOf("Big", "Grundlagen"),
        ),
        Lesson(
            id = "tips",
            title = "Tipps & Strategie",
            summary = "Eine gute Reihenfolge und ein frischer Blick beim Rätseln.",
            body = "Ein guter Sudoku-Weg ist immer die gleiche Reihenfolge: erst einfache Züge, dann komplexe Muster. " +
                "Suche zuerst nach Naked und Hidden Singles, bevor du Pair-Techniken einsetzt.\n\n" +
                "Wenn du feststeckst, wechsle die Perspektive und prüfe eine einzelne Zahl in allen Zeilen und Spalten. " +
                "Eine kurze Pause hilft oft mehr als langes Rätseln, weil du danach Muster mit frischem Blick siehst.\n\n" +
                "Kontrolliere nach jedem gesetzten Wert alle betroffenen Einheiten auf neue Möglichkeiten. " +
                "Notizen schützen vor Fehlern, aber überlade eine Zelle nicht mit zu vielen Kandidaten. " +
                "Mit der Zeit erkennst du Pointing Pairs und X-Wings immer schneller.",
            tags = listOf("Strategie", "Tipps"),
        ),
    )
}
