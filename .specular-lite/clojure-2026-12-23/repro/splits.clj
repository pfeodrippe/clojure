;; random use of spliterators, iterators and (parallel) streams of every collection type against ArrayList/HashSet copies.  splits.clj SEED N
(println (clojure-version))
(import '[java.util Spliterator ArrayList Collection] '[java.util.function Consumer Predicate] 'java.util.stream.StreamSupport)
(def ^java.util.Random rnd (java.util.Random. (parse-long (or (first *command-line-args*) "1"))))
(defn ri [n] (.nextInt rnd (int n)))
(defrecord R [a b c])
(def kinds {:vector #(vec (range %)) :subvec #(subvec (vec (range (+ 5 %))) 3 (+ 3 %)) :list #(apply list (range %)) :range #(range %) :lazy #(map inc (range %)) :set #(set (range %)) :sorted-set #(into (sorted-set) (range %))
  :vector-of #(into (vector-of :long) (range %)) :queue #(into clojure.lang.PersistentQueue/EMPTY (range %)) :repeat #(repeat % :x) :cons #(cons 1 (range %)) :map-entries #(.entrySet ^java.util.Map (zipmap (range %) (range %)))
  :map-keys #(.keySet ^java.util.Map (zipmap (range %) (range %))) :map-vals #(.values ^java.util.Map (zipmap (range %) (range %))) :sorted-map-entries #(.entrySet ^java.util.Map (into (sorted-map) (map vector (range %) (range %)))) :sorted-keys #(.keySet ^java.util.Map (into (sorted-map) (map vector (range %) (range %))))
  :small-map #(.entrySet ^java.util.Map (into {} (map vector (range (mod % 9)) (range)))) :record #(.entrySet ^java.util.Map (into (->R 1 2 3) (map vector (range (mod % 20)) (range)))) :chunked-seq #(or (seq (vec (range %))) ()) :rseq #(or (rseq (vec (range %))) ()) :string-seq #(or (seq (apply str (repeat % \a))) ()) :entry (fn [_] (first {1 2}))})
(def bad (atom {})) (def n (atom 0))
(defn note [k op info] (swap! bad update [k op] (fn [[c b]] [(inc (or c 0)) (if (or (nil? b) (< (count (pr-str info)) (count (pr-str b)))) info b)])))
(defn play [^Collection c script]        ; interpret a script of tryAdvance/trySplit/forEachRemaining over a tree of spliterators; elements in encounter order
  (letfn [(go [^Spliterator s script] (let [sized (.hasCharacteristics s Spliterator/SIZED) est (.estimateSize s)
             r (loop [pre [] acc [] [o & more] script] (case o :adv (let [x (volatile! ::none)] (if (.tryAdvance s (reify Consumer (accept [_ v] (vreset! x v)))) (recur pre (conj acc @x) more) (recur pre acc more)))
                    :split (if-let [p (.trySplit s)] (recur pre (into acc (go p (take 2 more))) (drop 2 more)) (recur pre acc more)) nil (let [a (ArrayList.)] (.forEachRemaining s (reify Consumer (accept [_ v] (.add a v)))) (into acc a))))]
             (when (and sized (not= est (count r))) (throw (ex-info (str "estimateSize " est " but " (count r)) {}))) r))] (go (.spliterator c) script)))
(dotimes [_ (parse-long (or (second *command-line-args*) "60000"))]
  (let [k (rand-nth (keys kinds)) sz (if (zero? (ri 20)) (+ 1000 (ri 3000)) (ri 120)) ^Collection c ((kinds k) sz) l (ArrayList. ^Collection (vec (seq c))) script (vec (repeatedly (ri 8) #(if (zero? (ri 2)) :adv :split))) par (zero? (ri 2)) a (ri (inc (count l))) b (ri (inc (count l)))
        st (fn [^Collection x] (if par (.parallelStream x) (.stream x)))
        ops {:script [#(play c script) #(vec l)] :limit [#(vec (.toArray (.limit (st c) a))) #(vec (.toArray (.limit (st l) a)))] :skip-limit [#(vec (.toArray (.limit (.skip (st c) a) b))) #(vec (.toArray (.limit (.skip (st l) a) b)))]
             :filter-count [#(.count (.filter (st c) (reify Predicate (test [_ x] (odd? (hash x)))))) #(.count (.filter (st l) (reify Predicate (test [_ x] (odd? (hash x))))))] :sorted-toarray [#(vec (.toArray (.sorted (st c) (fn [x y] (compare (hash x) (hash y)))))) #(vec (.toArray (.sorted (st l) (fn [x y] (compare (hash x) (hash y))))))]
             :distinct [#(vec (.toArray (.distinct (st c)))) #(vec (.toArray (.distinct (st l))))] :count [#(.count (st c)) #(.count (st l))] :find [#(.orElse (.findFirst (st c)) nil) #(.orElse (.findFirst (st l)) nil)] :iterator [#(vec (iterator-seq (.iterator (st c)))) #(vec l)]
             :takewhile [#(vec (.toArray (.takeWhile (st c) (reify Predicate (test [_ x] (not= 0 (mod (hash x) 11))))))) #(vec (.toArray (.takeWhile (st l) (reify Predicate (test [_ x] (not= 0 (mod (hash x) 11)))))))]}
        [op [f g]] (rand-nth (seq ops)) run #(try (%) (catch Throwable t [:ex (.getSimpleName (class t)) (ex-message t)])) x (run f) y (run g)]
    (swap! n inc) (when (not= x y) (note k op [sz (if (= op :script) script [par a b]) (if (and (vector? x) (vector? y)) (let [i (or (first (remove #(= (nth x % ::e) (nth y % ::e)) (range))) 0)] [:at i (take 3 (drop i x)) (take 3 (drop i y)) (count x) (count y)]) [x y])]))))
(println @n "runs; different:") (doseq [[k v] (sort-by str @bad)] (println "  " k (pr-str v)))
(System/exit 0)
