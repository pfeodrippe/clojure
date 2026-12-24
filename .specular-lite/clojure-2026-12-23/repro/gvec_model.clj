;; vector-of against ordinary vectors; reduce-kv against seq on 14 kinds of maps and vectors; clojure.data/diff against its promises.  gvec_model.clj SEED ROUNDS
(println (clojure-version))
(require '[clojure.data :as d])
(def seed (parse-long (or (first *command-line-args*) "1"))) (def rounds (parse-long (or (second *command-line-args*) "3000")))
(def ^java.util.Random rnd (java.util.Random. seed)) (defn ri [n] (.nextInt rnd (int n))) (defn pick [c] (nth c (ri (count c))))
(def bad (atom {})) (def checks (atom 0))
(defn res [f] (try (let [x (f)] (if (seq? x) (doall x) x)) (catch Throwable t [:throws (.getSimpleName (class t))])))
(defn ck [k input f g] (swap! checks inc) (let [a (res f) b (res g)] (when-not (and (= a b) (= b a)) (swap! bad update k (fn [[n x]] [(inc (or n 0)) (or x {:in input :got a :want b})])))))
(def conv {:int int :long long :double double :float float :short short :byte byte :char char :boolean #(even? (long %))})
(defn gvec-round []
  (let [t (pick (keys conv)) c (conv t) n (pick [0 1 2 31 32 33 63 64 65 1023 1024 1025 1056 1057 1058 1100 (ri 2200)]) xs (mapv #(c (mod % 100)) (repeatedly n #(ri 1000))) g0 (into (vector-of t) xs)
        val #(c (ri 100))
        [g v] (loop [g g0 v xs k (ri 12)] (if (zero? k) [g v] (case (int (ri 5)) 0 (let [x (val)] (recur (conj g x) (conj v x) (dec k))) 1 (if (seq v) (recur (pop g) (pop v) (dec k)) (recur g v (dec k)))
                  2 (if (seq v) (let [i (ri (inc (count v))) x (val)] (recur (assoc g i x) (assoc v i x) (dec k))) (recur g v (dec k))) 3 (let [a (ri (inc (count v))) b (+ a (ri (inc (- (count v) a))))] (if (zero? (ri 3)) (recur (subvec g a b) (subvec v a b) (dec k)) (recur g v (dec k)))) 4 (recur g v (dec k)))))
        i (- (ri (+ 4 (count v))) 2) in [t (count v) i] x (val) k (ri 40)]
    (doseq [[nm f] {:seq seq :rseq rseq :count count :peek peek :pop pop :hash hash :hashCode #(.hashCode ^Object %) :nth #(nth % i) :nth-default #(nth % i :no) :get #(get % i) :invoke #(% i) :contains #(contains? % i) :find #(find % i) :assoc #(assoc % i x) :empty empty :reduce #(reduce (fn [a b] (conj a b)) [] %) :reduce1 #(reduce (fn [a b] [a b]) (take 40 (seq %)))
                    :reduce-direct #(reduce (fn ([] :none) ([a b] (if (vector? a) (conj a b) [a b]))) %) :reduced #(reduce (fn [a b] (if (= (count a) k) (reduced a) (conj a b))) [] %) :kv #(reduce-kv (fn [a i b] (conj a [i b])) [] %) :kv-reduced #(reduce-kv (fn [a i b] (if (= i k) (reduced a) (conj a [i b]))) [] %) :iter #(iterator-seq (.iterator ^Iterable %)) :array #(vec (.toArray ^java.util.Collection %)) :array2 #(vec (.toArray ^java.util.Collection % (object-array k)))
                    :index #(.indexOf ^java.util.List % x) :last #(.lastIndexOf ^java.util.List % x) :has #(.contains ^java.util.List % x) :chunks #(map inc' (map (fn [_] 1) %)) :drop #(drop k %) :nthrest #(nthrest % k) :partition #(partition-all 7 %) :into #(into [] (map identity) %) :into-self #(into % (take 5 (seq %))) :sort #(if (= t :boolean) nil (sort %)) :compare #(if (= t :boolean) nil (compare % (assoc v 0 x))) :pr pr-str :str str :meta #(meta (conj (with-meta % {:a 1}) x)) :meta2 #(meta (pop (with-meta % {:a 1}))) :sublist #(when (> (count %) 3) (vec (.subList ^java.util.List % 1 3)))
                    :list-iterator #(let [it (.listIterator ^java.util.List % (min k (count %)))] [(.hasNext it) (.hasPrevious it) (when (.hasPrevious it) (.previous it))]) :containsAll #(.containsAll ^java.util.List % (take 3 (seq %))) :stream #(vec (.toArray (.stream ^java.util.Collection %))) :key-set #(set (keys (zipmap (range) %))) :rseq2 #(take 5 (drop k (rseq %))) :last-seq #(last %) :next #(next (next (seq %)))  :nth-seq #(nth (seq %) k :no) :chunk-rest #(when-let [s (seq %)] (seq (chunk-rest s))) :chunk-first #(when-let [s (seq %)] (count (chunk-first s)))}
            :when (not (and (= nm :hash) false))]
      (ck [:gvec nm] in #(f g) #(f v)))))
(defrecord R [a b])
(defn kv-round []
  (let [n (ri 60) ks (distinct (repeatedly n #(pick [(ri 100) (keyword (str (ri 100))) (str (ri 50)) (- (ri 1000))]))) m (into {} (map vector ks (repeatedly #(ri 9)))) ints (into {} (repeatedly n #(vector (ri 500) (ri 9)))) stop (ri 20)
        things {:hash m :array (apply array-map (mapcat identity (take 8 m))) :sorted (into (sorted-map) ints) :desc (into (sorted-map-by >) ints) :record (assoc (->R 1 2) :c 3 "d" 4) :java (java.util.HashMap. ^java.util.Map m) :tree (java.util.TreeMap. ^java.util.Map ints) :nil nil :transient-made (persistent! (reduce (fn [t [k v]] (assoc! t k v)) (transient {}) m)) :struct (struct-map (create-struct :a :b) :a 1 :b 2 :c 3) :ns-map (ns-interns 'clojure.data) :dissoced (reduce dissoc m (take 10 ks)) :bean (bean (java.util.Date.)) :entry-seq (seq m)}]
    (doseq [[nm m] things]
      (ck [:kv nm] nm #(reduce-kv (fn [a k v] (conj a [k v])) [] m) #(mapv (fn [e] [(key e) (val e)]) m))
      (ck [:kv-reduced nm] nm #(reduce-kv (fn [a k v] (if (= (count a) stop) (reduced a) (conj a [k v]))) [] m) #(vec (take stop (map (fn [e] [(key e) (val e)]) m))))
      (when-not (#{:entry-seq :nil} nm) (ck [:update-vals nm] nm #(update-vals m str) #(into {} (map (fn [[k v]] [k (str v)])) m)) (ck [:update-keys nm] nm #(update-keys m str) #(into {} (map (fn [[k v]] [(str k) v])) m)) (ck [:keys nm] nm #(keys m) #(seq (map key m))) (ck [:vals nm] nm #(vals m) #(seq (map val m)))))))
(defn value [d] (case (int (ri (if (pos? d) 9 5))) 0 (ri 3) 1 nil 2 (pick [:a :b]) 3 false 4 "s" 5 (vec (repeatedly (ri 4) #(value (dec d)))) 6 (into {} (repeatedly (ri 4) #(vector (pick [:a :b :c nil]) (value (dec d))))) 7 (set (repeatedly (ri 4) #(value (dec d)))) 8 (apply list (repeatedly (ri 3) #(value (dec d))))))
(defn diff-round [] (let [a (value 3) b (value 3) [x y z] (d/diff a b) [p q r] (d/diff b a)]
  (ck [:diff :mirror] [a b] (constantly [x y z]) (constantly [q p r])) (ck [:diff :same] a #(d/diff a a) (constantly [nil nil a])) (ck [:diff :equal-iff] [a b] #(and (nil? x) (nil? y)) #(= a b))))
(dotimes [_ rounds] (gvec-round) (kv-round) (dotimes [_ 5] (diff-round)))
(println @checks "checks") (doseq [[k [n x]] (sort-by (comp str key) @bad)] (println " " k n (let [s (binding [*print-length* 12] (pr-str x))] (subs s 0 (min 330 (count s))))))
