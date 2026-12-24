;; drop/nthrest/nthnext/reduce on every source that implements IDrop, at every point of its seq, against plain sequences; stream-* against the collection functions
;; drop_model.clj SEED N
(println (clojure-version))
(def ^java.util.Random rnd (java.util.Random. (parse-long (or (first *command-line-args*) "1"))))
(defn ri [n] (.nextInt rnd (int n)))
(def bad (atom {})) (def n (atom 0))
(defn cmp [k info a b] (swap! n inc) (let [f (fn [x] (try (let [r (x)] (if (sequential? r) (vec r) r)) (catch Throwable t [:ex (class t)]))) x (f a) y (f b)]
  (when (not= x y) (swap! bad update k (fn [[c b]] [(inc (or c 0)) (or b [info x y])])))))
(defn src []
  (let [k (ri 90)]
    (case (int (ri 9))
      0 [:vec (vec (range k))] 1 [:range (range (ri 50) (+ 50 k))] 2 [:range-step (range 0 (* 3 k) 3)] 3 [:repeat (repeat k :x)] 4 [:string (apply str (map #(char (+ 65 (mod % 40))) (range k)))]
      5 [:amap (into (array-map) (map #(vector % %) (range (mod k 9))))] 6 [:subvec (subvec (vec (range 100)) (ri 10) (+ 10 k))] 7 [:neg-range (range k (- k) (- (inc (ri 4))))] 8 [:bigrange (range (+ (bigint 9223372036854775800) (ri 5)) (+ (bigint 9223372036854775800) k))])))
(defn a-num [] (case (int (ri 7)) 0 (ri 100) 1 (- (ri 5)) 2 (+ (ri 40) 0.5) 3 (/ (inc (ri 99)) 7) 4 (int (ri 60)) 5 (bigint (ri 50)) 6 32))
(dotimes [_ (parse-long (or (second *command-line-args*) "150000"))]
  (let [[k s] (src) pl (apply list (seq s)) steps (repeatedly (ri 4) #(vector (ri 5) (a-num)))
        go (fn [slow] (reduce (fn [c [o m]] (case (int o) 0 (if slow (drop m (map identity c)) (drop m c)) 1 (if slow (nthrest (sequence (map identity) c) m) (nthrest c m)) 2 (nthnext c m) 3 (rest c) 4 (next c))) (if slow pl s) steps))]
    (cmp [k :seq] [s steps] #(seq (go false)) #(seq (go true)))
    (cmp [k :reduce] [s steps] #(reduce (fn [a x] (if (= (count a) 40) (reduced a) (conj a x))) [] (go false)) #(reduce (fn [a x] (if (= (count a) 40) (reduced a) (conj a x))) [] (go true)))
    (cmp [k :reduce1] [s steps] #(reduce (fn [a x] [a x]) (go false)) #(reduce (fn [a x] [a x]) (go true)))
    (cmp [k :count-hash] [s steps] #(let [g (seq (go false))] [(count g) (hash g) (.hashCode (vec g))]) #(let [g (seq (go true))] [(count g) (hash g) (.hashCode (vec g))]))
    (let [st #(.stream ^java.util.Collection (vec s)) xf (rand-nth [(map identity) (take 3) (partition-all 4) (comp (filter some?) (take-while some?) (partition-all 7) (take 2)) cat (distinct)]) to (rand-nth [[] () #{} nil (sorted-set-by (fn [a b] (compare (str a) (str b)))) (with-meta [] {:m 1})])]
      (cmp [:stream-seq] [s] #(stream-seq! (st)) #(seq s))
      (cmp [:stream-into] [s to] #(let [r (stream-into! to (st))] [r (meta r)]) #(let [r (into to s)] [r (meta r)]))
      (cmp [:stream-into-xf] [s to] #(let [r (stream-into! to xf (st))] [r (meta r)]) #(let [r (into to xf s)] [r (meta r)]))
      (cmp [:stream-transduce] [s] #(stream-transduce! xf conj (st)) #(transduce xf conj (vec s)))
      (cmp [:stream-reduce] [s] #(stream-reduce! (fn [a x] (if (= x 3) (reduced [a :r]) [a x])) (st)) #(reduce (fn [a x] (if (= x 3) (reduced [a :r]) [a x])) (vec s))))))
(println @n "checks; different:") (doseq [[k [c b]] @bad] (println "  " k c (pr-str b)))
