(ns names.dash)
(defn row-count [xs] [:row-count (count xs)])
(defn row_count [xs] [:row_count "for SQL"])
(defn run [] [(row-count [1 2 3]) (row_count [1 2 3])])
