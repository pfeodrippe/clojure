;; random text through both readers: which exceptions that aren't meant for the user come out, and where do clojure.core and clojure.edn read different things?
(println (clojure-version))
(require '[clojure.edn :as edn] '[clojure.walk :as walk])
(def toks ["(" ")" "[" "]" "{" "}" "#{" "#" "'" "`" "~" "~@" "@" "^" "\"" "\\" ":" "::" "/" "." "-" "+" "0" "1" "9" "a" "b" "x" "N" "M" "e" "r" "u" "o" "0x" "2r" "36r" "/" " " " " " " "\n" "," ";" "#_" "#?" "#?@" "#:" "#::" "#'" "#^" "##" "##NaN" "#!" "#<" "#=" "%" "%1" "%&" "&" "*" "!" "?" "nil" "true" "inst" "uuid" "\\u00e9" "\\newline" "\\o7" "é" "λ" "\u0000" "\ud83d" "(" "[" "1.5" "1/2" "a/b" ":k" "\"s\"" "#a" "#a/b" ":clj" ":default" "=" "<" "_" "|" "$" "#inst \"2020\"" "\\u" "\"\\u12\"" "\"\\8\"" "\r"])
(defn norm [x] (walk/postwalk #(cond (instance? java.util.regex.Pattern %) [:re (str %)] (and (double? %) (Double/isNaN %)) :nan :else %) x))
(let [seed (parse-long (or (first *command-line-args*) "1")) rnd (java.util.Random. seed) ri #(.nextInt rnd (int %)) odd (atom {}) diff (atom {}) n 600000
      ok #{RuntimeException IllegalArgumentException NumberFormatException IllegalStateException ArithmeticException clojure.lang.LispReader$ReaderException clojure.lang.EdnReader$ReaderException clojure.lang.ExceptionInfo}
      run (fn [f s] (try [:ok (norm (f s))] (catch Throwable t [:ex (class t) (str (ex-message t))])))
      small (fn [m k s info] (swap! m update k (fn [[c best i]] [(inc (or c 0)) (if (or (nil? best) (< (count s) (count best))) s best) (if (or (nil? best) (< (count s) (count best))) info i)])))]
  (binding [*read-eval* false *default-data-reader-fn* (fn [t v] [:tag t v])]
    (dotimes [_ n]
      (let [s (apply str (repeatedly (inc (ri 7)) #(toks (ri (count toks))))) a (run read-string s) b (run #(edn/read-string {:default (fn [t v] [:tag t v])} %) s) q (run edn/read-string s)]
        (doseq [[w r] [[:core a] [:edn b] [:edn-plain q]]] (when (and (= :ex (first r)) (not (ok (second r)))) (small odd [w (second r)] s (nth r 2))))
        (when (and (= :ok (first b)) (not (re-find #"['`~@^%]|#\(|#\?|#=|;|\\u" s)))
          (when-not (= (second a) (second b)) (small diff (if (= :ok (first a)) :both-read-different [:core-fails (let [m (nth a 2)] (subs m 0 (min 40 (count m))))]) s [(second a) :edn (second b)])))
        (when (and (= :ok (first a)) (= :ex (first b)) (not (re-find #"['`~@^%]|#\(|#\?|#=|::|#\"|#'|#!|#<" s))) (small diff [:edn-fails (let [m (nth b 2)] (subs m 0 (min 40 (count m))))] s (second a))))))
  (println n "texts; odd exceptions:") (doseq [[k v] @odd] (println "  " k (pr-str v))) (println "readers differ:") (doseq [[k v] (sort-by (comp - first val) @diff)] (println "  " k (binding [*print-meta* true] (pr-str v)))))
