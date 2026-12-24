;; random operations on maps with 0..80 keyword keys (array map up to 64) and mixed keys, against java.util.HashMap
(def r (java.util.Random. (Long/parseLong (or (first *command-line-args*) "1"))))
(defn ri [n] (.nextInt ^java.util.Random r n))
(def kws (mapv #(keyword (str "k" %)) (range 90)))
(def others (vec (concat [nil 0 1 "k1" 'k1 1.0 [1] '(1) #{1} {:a 1}] (range 100 130) (map str (range 20)))))
(defn k [mix] (if (< (ri 100) mix) (others (ri (count others))) (kws (ri 90))))
(def bad (atom 0))
(defn check [m ^java.util.Map j what]
  (let [ok (and (= (count m) (.size j)) (= m j) (= (into {} j) m) (= (hash m) (hash (into (hash-map) j))) (= (.hashCode ^Object m) (.hashCode j))
                (every? (fn [e] (and (contains? m (key e)) (= (val e) (get m (key e) ::nf)) (= (val e) (val (find m (key e)))))) j)
                (= (set (keys m)) (set (.keySet j))) (= (reduce-kv (fn [a k v] (+ a v)) 0 m) (reduce + (.values j)))
                (= (count (seq m)) (.size j)) (= {:m 1} (meta m)) (= ::nf (get m ::zz ::nf)))]
    (when-not ok (when (< (swap! bad inc) 5) (println "BAD" what (class m) (count m) (.size j) (meta m) (remove (fn [e] (= (val e) (get m (key e) ::nf))) j) (remove (fn [e] (= (val e) (.get j (key e)))) m))))))
(dotimes [round 3000]
  (let [mix ([0 0 3 50] (ri 4)) j (java.util.HashMap.) steps (ri 160)]
    (loop [m (with-meta {} {:m 1}) i 0]
      (when (zero? (mod i 16)) (check m j i))
      (if (< i steps)
        (recur (case (int (ri 5))
                 (0 1) (let [x (k mix) v (ri 1000)] (.put j x v) (assoc m x v))
                 2 (let [x (k mix)] (.remove j x) (dissoc m x))
                 3 (loop [t (transient m) n (ri 40)] (if (pos? n) (let [x (k mix) v (ri 1000)] (if (< (ri 4) 3) (do (.put j x v) (recur (assoc! t x v) (dec n))) (do (.remove j x) (recur (dissoc! t x) (dec n)))))
                          (do (assert (= (count t) (.size j))) (when (pos? (.size j)) (let [x (first (.keySet j))] (assert (= (get t x ::nf) (.get j x))) (assert (contains? t x)))) (persistent! t))))
                 4 (let [o (into {} (repeatedly (ri 20) (fn [] [(k mix) (ri 1000)])))] (.putAll j o) (merge m o)))
               (inc i))
        (check m j "end")))))
(println "3000 rounds," @bad "bad")
(let [bad (atom 0)]
  (doseq [t [:int :long :double :byte] n (concat (range 0 100) [1023 1024 1025 1055 1056 1057 2000 33000])]
    (let [xs (map #(mod % 100) (range n)) v (into (vector-of t) xs) s (into [] v)]
      (when-not (and (= (reduce-kv (fn [a i x] (+ a (* i x))) 0.0 v) (reduce-kv (fn [a i x] (+ a (* i x))) 0.0 s))
                     (= (reduce-kv conj [] v) (reduce-kv conj [] s))
                     (every? (fn [c] (= (reduce-kv (fn [a i x] (if (= i c) (reduced [i x]) a)) :none v) (reduce-kv (fn [a i x] (if (= i c) (reduced [i x]) a)) :none s))) [0 31 32 33 (dec n)])
                     (every? (fn [d] (= (reduce + 0 (drop d v)) (reduce + 0 (drop d s)))) [0 1 31 32 33 64 (dec n)])) (swap! bad inc) (println "vector-of" t n))))
  (println "vector-of bad" @bad))
(doseq [n [65504 65505 65536 70000 131073]] (let [v (into (vector-of :int) (range n))] (assert (= (reduce + (drop 3 v)) (reduce + (drop 3 (range n)))))))
(println "done")
