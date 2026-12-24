;; 34. pprint of a lazy value whose elements print from other threads: whole pieces of output appear twice or are lost.
;;     The pretty writer writes to the real writer inside dosync, so a retry writes again (pprint/pretty_writer.clj, column_writer.clj).
(require '[clojure.pprint :as pp])
(println (clojure-version))
(defn visible [s] (count (remove #(Character/isWhitespace (char %)) s)))
(defn run [printer mapper] ;; [texts that appear twice, printed characters too many (+) or too few (-)]; mixed lines alone change neither
  (let [sw (java.io.StringWriter.) items (range 60) log #(str "<log" % ">") value #(str "<val" % ">")
        _ (binding [*out* sw] (printer (mapper (fn [x] (println (log x)) (value x)) items)))
        s (str sw) n (frequencies (re-seq #"<(?:log|val)\d+>" s))]
    [(count (filter #(> (val %) 1) n)) (- (visible s) (visible (pr-str (map value items))) (visible (apply str (map log items))))]))
(defn many [name printer mapper]
  (let [rs (repeatedly 200 #(run printer mapper))]
    (println (format "%-24s of 200 runs: %3d with a text twice, %3d with too many characters, %3d with too few" name
                     (count (filter (comp pos? first) rs)) (count (filter (comp pos? second) rs)) (count (filter (comp neg? second) rs))))))
(many "pprint, map" pp/pprint map)
(many "prn, pmap" prn pmap)
(many "pprint, pmap" pp/pprint pmap)
(many "pprint, pmap in a doall" #(pp/pprint (doall %)) pmap)
(shutdown-agents)
