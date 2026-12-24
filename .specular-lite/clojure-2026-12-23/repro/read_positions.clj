(println (clojure-version))
(import '[clojure.lang LineNumberingPushbackReader] '[java.io StringReader])
(let [rnd (java.util.Random. 7) ri #(.nextInt rnd (int %)) pick #(nth % (ri (count %))) bad (atom {}) n (atom 0)
      ws #(pick [" " "\n" "\r\n" "\t" " ; c (a\n" "\n\n" "," "  " " #_x " " #_ (a\n b) " "\r\n\r\n" "; a\r\n" "\f" " #! x\n"])
      atom* #(pick ["a" "1" "\"s\"" "\"a\nb\"" "\"a\r\nb\"" ":k" "\\a" "nil" "1.5" "\\newline" "#\"r\n\"" "'x" "@y" "#'z" "\"é\"" "::l" "1/2" "\"\\n\"" "[]" "#inst \"2020\""])]
  (letfn [(form [d] (if (or (zero? d) (zero? (ri 3))) {:s (atom*)} (let [ks (repeatedly (ri 4) #(form (dec d))) [o c] (pick [["(" ")"] ["[" "]"] ["#{" "}"]])
                                            kids (loop [s o [k & m] ks ps []] (if k (let [w (if (zero? (ri 3)) (ws) "")] (recur (str s w (:s k) (ws)) m (conj ps [(count (str s w)) k]))) [s ps]))] {:s (str (first kids) c) :kids (second kids) :o o})))
          (pos [text off] (let [pre (subs text 0 off) lines (count (re-seq #"\r\n|\n" pre)) i (.lastIndexOf ^String pre "\n")] [(inc lines) (- off i)]))
          (walk [text off f x] (when (and (:kids f) (not= "#{" (:o f)) (seq? x)) (let [m (meta x) off2 (if (= (:o f) "^:m (") (+ off 4) off) want (pos text off2)] (swap! n inc) (when (and (seq x) (not= want [(:line m) (:column m)])) (swap! bad update :pos (fnil conj []) [text off2 want m (pr-str x)])) ))
            (when (and (:kids f) (not= "#{" (:o f)) (= (count x) (count (:kids f)))) (doall (map (fn [[o k] y] (walk text (+ off o) k y)) (:kids f) x))))]
    (dotimes [_ 60000]
      (let [fs (repeatedly (inc (ri 4)) #(form 3)) [text ps] (loop [s "" [k & m] fs ps []] (if k (let [w (if (zero? (ri 2)) (ws) "") sep (ws)] (recur (str s w (:s k) sep) m (conj ps [(count (str s w)) k (str w (:s k)) sep]))) [s ps]))
            r (LineNumberingPushbackReader. (StringReader. text))]
        (try (loop [ps ps carry ""] (when-let [[off k full sep] (first ps)]
          (let [before [(.getLineNumber r) (.getColumnNumber r)] [x s] (read+string r false :eof)]
            (swap! n inc)
            (let [want (.trim ^String (.replace (str carry full) "\r\n" "\n"))]
              (when-not (= want s) (swap! bad update :string (fnil conj []) [text want s])))
            (walk text off k x)
            (recur (next ps) sep))))
          (catch Throwable t (when-not (re-find #"Duplicate|Unreadable" (str t)) (swap! bad update :ex (fnil conj []) [text (str t)])))))))
  (println @n (update-vals @bad count)) (doseq [[k v] @bad] (println k) (run! prn (take 5 (sort-by (comp count pr-str) v)))))
