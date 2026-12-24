;; known, CLJ-2787 (closed as Fixed, but the change is in neither master nor 1.12.6): drop, nthrest and nthnext throw for n above Integer/MAX_VALUE on vectors, ranges, strings, repeats and small maps
(println (clojure-version))
(doseq [[k c] [["[1 2 3]" [1 2 3]] ["(range 5)" (range 5)] ["(repeat 5 1)" (repeat 5 1)] ["(seq \"abc\")" (seq "abc")] ["{1 2}" {1 2}] ["'(1 2)" '(1 2)] ["(map inc [1 2])" (map inc [1 2])] ["#{1 2}" #{1 2}]]]
  (println (format "    %-16s" k) (for [m [3000000000 Long/MAX_VALUE ##Inf]] (list 'drop m '=> (try (vec (drop m c)) (catch Throwable t (symbol (str (.getSimpleName (class t)) ": " (ex-message t)))))))))
