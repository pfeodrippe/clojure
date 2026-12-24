(println (clojure-version))
(require '[clojure.instant :as i])
(let [rnd (java.util.Random. 3) ri #(.nextInt rnd (int %)) bad (atom {}) n (atom 0) p2 #(format "%02d" %)]
  (dotimes [_ 200000]
    (let [y (format "%04d" (case (ri 4) 0 (ri 9999) (+ 1900 (ri 200)))) mo (inc (ri 13)) d (inc (ri 32)) h (ri 25) mi (ri 61) s (ri 62) frac (case (ri 4) 0 "" (str "." (apply str (repeatedly (inc (ri 11)) #(ri 10))))) off (case (ri 4) 0 "" 1 "Z" 2 (str "+" (p2 (ri 25)) ":" (p2 (ri 61))) (str "-" (p2 (ri 25)) ":" (p2 (ri 61))))
          st2 (let [parts [y (str "-" (p2 mo)) (str "-" (p2 d)) (str "T" (p2 h)) (str ":" (p2 mi)) (str ":" (p2 s)) frac] k (if (zero? (ri 3)) (inc (ri 7)) 7)] (str (apply str (take k parts)) (when (> k 3) off)))
          full (let [[_ d t o] (re-matches #"([^T]*)(?:T([^Z+-]*)(.*))?" st2) d (case (count d) 4 (str d "-01-01") 7 (str d "-01") d) t (case (count (or t "")) 0 "00:00:00" 2 (str t ":00:00") 5 (str t ":00") t) t (let [[a b] (.split ^String t "\\.")] (if b (str a "." (subs b 0 (min 9 (count b)))) a))] (str d "T" t (if (or (nil? o) (= o "")) "Z" o)))
          want (try (.toInstant (java.time.OffsetDateTime/parse full)) (catch Exception _ :bad))
          got (try (.toInstant ^java.sql.Timestamp (i/read-instant-timestamp st2)) (catch Exception _ :bad)) got2 (try (.toInstant ^java.util.Date (i/read-instant-date st2)) (catch Exception _ :bad)) got3 (try (.toInstant ^java.util.Calendar (i/read-instant-calendar st2)) (catch Exception _ :bad))]
      (swap! n inc)
      (doseq [[k g w] [[:ts got want] [:date got2 (if (= want :bad) :bad (.truncatedTo ^java.time.Instant want java.time.temporal.ChronoUnit/MILLIS))] [:cal got3 (if (= want :bad) :bad (.truncatedTo ^java.time.Instant want java.time.temporal.ChronoUnit/MILLIS))]]]
        (when (not= g w) (swap! bad update [k (= w :bad) (= g :bad)] (fnil conj []) [st2 :java w :clojure g])))))
  (println @n (update-vals @bad count)) (doseq [[k v] @bad] (println k) (run! println (take 6 v))))
;; parse-*
(doseq [s ["" " 1" "1 " "+1" "-0" "0x10" "1e3" "1d" "1f" "NaN" "Infinity" "-Infinity" "1_000" "٣" "９" "0x1p3" "1." ".5" "." "+" "1-1-1-1-1" "99999999999999999999" "true" "TRUE" "true "]]
  (println (pr-str s) (map (fn [f] (try (f s) (catch Throwable t (.getSimpleName (class t))))) [parse-long parse-double parse-boolean parse-uuid])))
