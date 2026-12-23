;; Do persistent collections ever change once a transient has been made from them (or they from a transient)?
;; Colliding hashes included. Every version ever produced is re-checked at the end of its run.
(import 'java.util.Random)
(deftype C [^long id ^long h] clojure.lang.IHashEq (hasheq [_] (unchecked-int h)) Object (hashCode [_] (unchecked-int h)) (equals [_ o] (and (instance? C o) (= id (.-id ^C o)))) (toString [_] (str "C" id)))
(defn ks [^Random r mode] (case (int mode) 0 (keyword (str "k" (.nextInt r 150))) 1 (let [i (.nextInt r 300)] (->C i (mod (* 7919 i) 13)))
                             2 (.nextInt r 3000) 3 (let [i (.nextInt r 200)] (->C i (bit-shift-left (mod i 40) 5))) (if (zero? (.nextInt r 9)) nil (keyword (str "z" (.nextInt r 90))))))
(def bad (atom 0))
(defn fail! [& xs] (when (< (swap! bad inc) 5) (apply println "BROKEN" xs)))
(defn freeze [coll] (cond (map? coll) (java.util.HashMap. ^java.util.Map coll) (set? coll) (java.util.HashSet. ^java.util.Collection coll) :else (java.util.ArrayList. ^java.util.Collection coll)))
(defn same? [coll fz] (and (= (count coll) (count fz)) (= (count (seq coll)) (count fz)) (= fz (freeze coll))
    (cond (map? coll) (every? (fn [^java.util.Map$Entry e] (= (.getValue e) (get coll (.getKey e) ::nf))) (.entrySet ^java.util.Map fz)) (set? coll) (every? #(contains? coll %) fz) :else (every? #(= (nth fz %) (nth coll %)) (range (count fz))))))
(defn mrun [seed]
  (let [r (Random. seed) mode (.nextInt r 5) hist (volatile! [[{} (java.util.HashMap.)]])]
    (dotimes [_ (inc (.nextInt r 14))]
      (let [[m] (nth @hist (.nextInt r (count @hist)))                    ; branch from any earlier version
            t (loop [t (transient m) n (.nextInt r 200)] (if (zero? n) t (let [k (ks r mode)] (recur (if (< (.nextInt r 10) 4) (dissoc! t k) (assoc! t k (.nextInt r 1000))) (dec n)))))
            p (persistent! t)
            q (if (.nextBoolean r) (reduce (fn [m _] (let [k (ks r mode)] (if (.nextBoolean r) (dissoc m k) (assoc m k 1)))) p (range (.nextInt r 20))) p)]
        (try (assoc! t :late 1) (fail! "transient usable after persistent!") (catch IllegalAccessError _))
        (vswap! hist conj [p (freeze p)] [q (freeze q)])))
    (doseq [[m fz] @hist] (when-not (same? m fz) (fail! "map" seed)))))
(defn vrun [seed]
  (let [r (Random. seed) v0 (vec (range (nth [0 5 31 32 33 1024 1055 1056 1057 1089 2100] (.nextInt r 11)))) hist (volatile! [[v0 (freeze v0)]])]
    (dotimes [_ (inc (.nextInt r 10))]
      (let [[v] (nth @hist (.nextInt r (count @hist)))
            p (persistent! (loop [t (transient v) n (.nextInt r 120) c (count v)]
                (if (zero? n) t (case (.nextInt r 5) (0 1) (recur (conj! t n) (dec n) (inc c))
                                  2 (if (pos? c) (recur (assoc! t (.nextInt r c) (- n)) (dec n) c) (recur t (dec n) c))
                                  (if (pos? c) (recur (pop! t) (dec n) (dec c)) (recur t (dec n) c))))))]
        (vswap! hist conj [p (freeze p)] (let [q (conj p :x)] [q (freeze q)]) (let [q (if (seq p) (pop p) p)] [q (freeze q)]))))
    (doseq [[v fz] @hist] (when-not (same? v fz) (fail! "vector" seed)))))
(defn srun [seed]
  (let [r (Random. seed) mode (.nextInt r 5) hist (volatile! [[#{} (java.util.HashSet.)]])]
    (dotimes [_ (inc (.nextInt r 10))]
      (let [[s] (nth @hist (.nextInt r (count @hist)))
            p (persistent! (reduce (fn [t _] (let [k (ks r mode)] (if (< (.nextInt r 10) 4) (disj! t k) (conj! t k)))) (transient s) (range (.nextInt r 150))))]
        (vswap! hist conj [p (freeze p)])))
    (doseq [[s fz] @hist] (when-not (same? s fz) (fail! "set" seed)))))
(let [n (Long/parseLong (first *command-line-args*))]
  (dotimes [i n] (mrun i) (vrun i) (srun i))
  (println (clojure-version) "runs" (* 3 n) "broken" @bad))
