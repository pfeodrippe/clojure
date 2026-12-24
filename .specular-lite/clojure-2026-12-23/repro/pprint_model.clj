;; what pprint writes must read back as the same value: random data with the normal dispatch, real and cut code with code-dispatch
(println (clojure-version))
(require '[clojure.pprint :as pp] '[clojure.walk :as walk] '[clojure.java.io :as io])
(defn norm [x] (walk/postwalk (fn [y] (cond (instance? java.util.regex.Pattern y) [:re (str y)] (and (double? y) (Double/isNaN y)) :nan (and (symbol? y) (re-find #"^(p\d+|rest)__\d+#$|__auto__$" (name y))) 'gen :else y)) x))
(let [seed (parse-long (or (first *command-line-args*) "1")) rnd (java.util.Random. seed) ri #(.nextInt rnd (int %)) pick #(nth % (ri (count %))) bad (atom {}) n (atom 0)
      leaf #(pick [nil true false 1 -2 1.5 1/2 3N 2.5M "s" "a \"q\" \\ \n x" \a \newline \space :k :a/b 'x 'a/b "" #"a\.b" (quote (quote x)) (quote (deref y)) (quote (var z)) #inst "2020" #uuid "00000000-0000-0000-0000-000000000001" ##Inf 'clojure.core/map (apply str (repeat (ri 60) "w"))])
      gen (fn gen [d] (if (or (zero? d) (zero? (ri 4))) (leaf) (let [k (repeatedly (ri 6) #(gen (dec d)))] (case (ri 8) (0 1) (vec k) 2 (apply list k) 3 (set k) (4 5) (apply hash-map (if (odd? (count k)) (rest k) k)) 6 (seq k) 7 (map identity k)))))
      chk (fn [k x f] (swap! n inc) (let [s (try (f) (catch Throwable t (str "EX " t))) y (try (read-string s) (catch Throwable t [:unreadable (ex-message t)]))]
                                      (when-not (= (norm x) (norm y)) (swap! bad update k (fnil conj []) [x s]))))
      forms (vec (mapcat (fn [f] (with-open [r (java.io.PushbackReader. (io/reader f))] (binding [*ns* (create-ns 'user)] (doall (take-while #(not= % ::end) (repeatedly #(try (read {:eof ::end :read-cond :allow} r) (catch Exception _ ::end))))))))
                         (filter #(re-find #"\.clj$" (str %)) (file-seq (io/file (or (second *command-line-args*) "src/clj"))))))
      cut (fn cut [f] (if (and (seq? f) (seq f)) (case (ri 6) 0 (apply list (take (ri (inc (count f))) f)) (1 2) (apply list (map cut f)) 3 (apply list (cons (first f) (map cut (drop (ri 3) (rest f))))) f) (if (and (vector? f) (zero? (ri 4))) (vec (take (ri (inc (count f))) f)) f)))]
  (println "code forms" (count forms))
  (dotimes [_ 20000] (let [x (gen 4) m (pick [20 40 72 72 100 nil])] (chk :data x #(binding [pp/*print-right-margin* m] (with-out-str (pp/pprint x)))) (chk :pr x #(pr-str x)) (chk :ns-maps x #(binding [*print-namespace-maps* true pp/*print-right-margin* m] (with-out-str (pp/pprint x)))) (chk :base x #(with-out-str (pp/write x :pretty true :miser-width (pick [nil 10 40]) :right-margin (or m 72))))))
  (doseq [f forms m [30 72]] (chk :code f #(binding [pp/*print-right-margin* m] (with-out-str (pp/with-pprint-dispatch pp/code-dispatch (pp/pprint f))))))
  (dotimes [_ 20000] (let [f (cut (pick forms))] (when-not (re-find #"clojure.core/unquote" (pr-str f)) (chk :cut-code f #(with-out-str (pp/with-pprint-dispatch pp/code-dispatch (pp/pprint f)))))))
  (println @n "checks, wrong" (update-vals @bad count))
  (doseq [[k v] @bad x (take 12 (sort-by (comp count pr-str first) (distinct v)))] (println k (let [s (pr-str x)] (subs s 0 (min 300 (count s)))))))
(shutdown-agents)
