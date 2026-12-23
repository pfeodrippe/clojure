;; Differential test of collection code rewritten for 1.13. Same seed on two versions; prints one line per case.
(import 'java.util.Random)
(def seed (Long/parseLong (first *command-line-args*))) (def cases (Long/parseLong (second *command-line-args*)))
(def ^Random rnd (Random. seed))
(defn ri [n] (.nextInt rnd (int n)))
(defn pick [& xs] (nth xs (ri (count xs))))
(defrecord R [k0 k1])
(def kwp (atom 80))                                        ; percent keyword keys
(defn rkey [] (if (< (ri 100) @kwp) (keyword (str "k" (ri 160)))
                (case (ri 6) 0 nil 1 (str "s" (ri 60)) 2 (long (ri 60)) 3 [(ri 5) (ri 5)] 4 (symbol (str "y" (ri 40))) 5 (double (ri 30)))))
(defn rval [] (case (ri 5) 0 nil 1 false (ri 1000)))
(defn canon [x] (cond (map? x) (list 'map (sort-by pr-str (map (fn [[k v]] [k v]) x))) (set? x) (list 'set (sort-by pr-str x)) :else x))
(defn check-map [m model where]
  (let [ok (and (= (count m) (.size ^java.util.HashMap model) (count (seq m)) (count (keys m)))
                (every? (fn [^java.util.Map$Entry e] (and (contains? m (.getKey e)) (= (.getValue e) (get m (.getKey e) ::nf)) (= (.getValue e) (val (find m (.getKey e)))))) (.entrySet ^java.util.HashMap model))
                (= m (into {} (map (fn [[k v]] [k v]) (shuffle (vec m)))))
                (= (hash m) (hash (into {} (shuffle (vec m)))) (hash (apply hash-map (mapcat identity m))))
                (= (reduce-kv (fn [a k v] (conj a [k v])) #{} m) (set (map vec m))))]
    (when-not ok (println "BROKEN" where (pr-str (canon m)) (pr-str model)))
    ok))
(defn step [m ^java.util.HashMap model]
  (let [k (rkey) v (rval)]
    (case (ri 9)
      (0 1 2) (do (.put model k v) (assoc m k v))
      3 (do (.remove model k) (dissoc m k))
      4 (let [n (ri 90) t (loop [t (transient m) i 0]
                            (if (< i n)
                              (let [k (rkey) v (rval)]
                                (recur (case (ri 5) 0 (do (.remove model k) (dissoc! t k)) 1 (do (.put model k v) (conj! t [k v]))
                                                    2 (do (when (not= (get t k ::nf) (if (.containsKey model k) (.get model k) ::nf)) (println "BROKEN transient get" k))
                                                          (when (not= (count t) (.size model)) (println "BROKEN transient count")) t)
                                                    (do (.put model k v) (assoc! t k v))) (inc i))) t))]
          (persistent! t))
      5 (let [kvs (repeatedly (ri 12) (fn [] [(rkey) (rval)]))] (doseq [[k v] kvs] (.put model k v)) (into m kvs))
      6 (let [o (into {} (repeatedly (ri 40) (fn [] [(rkey) (rval)])))] (doseq [[k v] o] (.put model k v)) (merge m o))
      7 (let [o (into {} (repeatedly (ri 40) (fn [] [(rkey) (rval)])))]
          (doseq [[k v] o] (.put model k (if (.containsKey model k) [(.get model k) v] v))) (merge-with vector m o))
      8 (let [ks (repeatedly (ri 60) rkey) keep (set ks)] (doseq [k (vec (.keySet model))] (when-not (contains? keep k) (.remove model k))) (select-keys m ks)))))
(defn r [f] (try (let [x (f)] (pr-str (canon x) (meta x) (class x))) (catch Throwable t (str "THROWS " (.getName (class t))))))
(def oddities
  (let [vs [nil {} {:a 1} {:a 2 :b 3} [:b 2] [[:c 1]] (first {:e 1}) (sorted-map :a 5) (->R 1 2) #{} #{[:a 1]} '() '([:z 1]) "s" (with-meta {:m 1} {:mm 1}) (into {} (map (fn [i] [(keyword (str "q" i)) i]) (range 30))) (java.util.HashMap. {:j 1}) (transient {}) 7]]
    (concat (for [a vs b vs] [:merge a b]) (for [a vs b vs] [:mw a b]) (for [a vs b (take 8 vs) c (take 8 vs)] [:merge3 a b c]) (for [a vs b (take 8 vs) c (take 8 vs)] [:mw3 a b c])
            (for [a vs ks [nil [] [:a] '(:a :b :zz) #{:m} {:a 1} "ab"]] [:sel a ks]) (for [a vs b vs] [:into a b]) (for [a vs] [:merge1 a]) (for [a vs] [:get a]))))
(doseq [[op a b c :as o] oddities]
  (println "ODD" (pr-str op (class a) (when-not (= op :get) (class b)) (try (canon a) (catch Throwable _ '?)) (try (canon b) (catch Throwable _ '?)) c)
    "->" (.replaceAll ^String (r #(case op :merge (merge a b) :mw (merge-with vector a b) :merge3 (merge a b c) :mw3 (merge-with vector a b c) :sel (select-keys a b) :into (into a b) :merge1 [(merge a) (merge-with vector a) (merge nil a) (merge a nil)] :get [(get a :a) (get a :a 1) (get a nil 2)])) "@[0-9a-f]+" "@")))
(println "FUZZ")
(dotimes [i cases]
  (reset! kwp (pick 100 95 80 50 0))
  (let [model (java.util.HashMap.) mt {:meta i} m (loop [m (with-meta {} mt) n (ri 25)] (if (pos? n) (let [m2 (step m model)] (check-map m2 model [i n]) (recur m2 (dec n))) m))]
    (println i (hash m) (count m) (= mt (meta m)))))
(println "SETS")
(dotimes [i (quot cases 4)]
  (reset! kwp (pick 100 50 0))
  (let [model (java.util.HashSet.)
        s (loop [s #{} n (ri 12)] (if (zero? n) s
             (recur (if (even? n) (let [t (reduce (fn [t _] (let [k (rkey)] (if (pos? (ri 3)) (do (.add model k) (conj! t k)) (do (.remove model k) (disj! t k))))) (transient s) (range (ri 60)))] (persistent! t))
                        (let [k (rkey)] (.add model k) (conj s k))) (dec n))))]
    (when-not (and (= (count s) (.size model)) (every? #(and (contains? s %) (= % (s %)) (= % (get s % ::nf))) model)) (println "BROKEN set" s model))
    (println i (hash s) (count s))))
(println "VECS")
(dotimes [i (quot cases 4)]
  (let [n (pick 0 1 31 32 33 64 1055 1056 1057 1100)
        [v m] (reduce (fn [[v m] _] (let [t (transient v)]
                 (loop [t t m m k (ri 70)]
                   (if (zero? k) [(persistent! t) m]
                     (case (ri 4) 0 (if (pos? (count m)) (recur (pop! t) (pop m) (dec k)) (recur t m (dec k)))
                                  1 (if (pos? (count m)) (let [j (ri (count m)) x (rval)] (recur (assoc! t j x) (assoc m j x) (dec k))) (recur t m (dec k)))
                                  (let [x (rval)] (recur (conj! t x) (conj m x) (dec k)))))))) [(vec (range n)) (vec (range n))] (range (ri 5)))]
    (when-not (= v m) (println "BROKEN vec" n))
    (println i (hash v) (count v))))
(println "END")
