;; no bug expected: random chains of transducers against the same chain of seq functions, in every place that takes a transducer
(println (clojure-version))
(declare is-same)
(def steps
  {:map [#(map inc) #(map inc %)] :filter [#(filter odd?) #(filter odd? %)] :remove [#(remove #{3 4}) #(remove #{3 4} %)] :keep [#(keep (fn [x] (when (even? x) (quot x 2)))) #(keep (fn [x] (when (even? x) (quot x 2))) %)]
   :take [(fn [n] (take n)) (fn [n s] (take n s))] :drop [(fn [n] (drop n)) (fn [n s] (drop n s))] :take-nth [(fn [n] (take-nth (inc n))) (fn [n s] (take-nth (inc n) s))]
   :take-while [(fn [n] (take-while #(not= n %))) (fn [n s] (take-while #(not= n %) s))] :drop-while [(fn [n] (drop-while #(< % n))) (fn [n s] (drop-while #(< % n) s))]
   :distinct [#(distinct) #(distinct %)] :dedupe [#(dedupe) #(dedupe %)] :interpose [#(interpose 9) #(interpose 9 %)] :mapcat [#(mapcat (fn [x] (range (mod x 4)))) #(mapcat (fn [x] (range (mod x 4))) %)]
   :cat [#(comp (map (fn [x] [x x])) cat) #(apply concat (map (fn [x] [x x]) %))] :part-all [(fn [n] (comp (partition-all (inc n)) (map (fn [p] (reduce + p))))) (fn [n s] (map (fn [p] (reduce + p)) (partition-all (inc n) s)))]
   :part-by [(fn [n] (comp (partition-by #(quot % (inc n))) (map count))) (fn [n s] (map count (partition-by #(quot % (inc n)) s)))] :map-indexed [#(map-indexed +) #(map-indexed + %)] :keep-indexed [#(keep-indexed (fn [i x] (when (odd? i) x))) #(keep-indexed (fn [i x] (when (odd? i) x)) %)]
   :replace [#(replace {1 7 2 8}) #(replace {1 7 2 8} %)] :partitionv-all [(fn [n] (comp (partitionv-all (inc n)) (map (fn [p] (reduce + p))))) (fn [n s] (map (fn [p] (reduce + p)) (partitionv-all (inc n) s)))]})
(def with-n #{:take :drop :take-nth :take-while :drop-while :part-all :part-by :partitionv-all})
(let [seed (parse-long (or (first *command-line-args*) "1")) rnd (java.util.Random. seed) ri #(.nextInt rnd (int %)) pick #(nth % (ri (count %))) bad (atom 0) n (atom 0)
      srcs [vec #(apply list %) #(into-array Object %) #(java.util.ArrayList. ^java.util.Collection %) #(map identity %) #(java.util.LinkedList. ^java.util.Collection %) #(eduction (map identity) %) #(rest (cons 0 %)) #(subvec (into [0 0] %) 2) #(long-array %)]
      ways {:into #(into [] %1 %2) :sequence #(sequence %1 %2) :sequence-iter #(iterator-seq (.iterator ^Iterable (eduction %1 %2))) :transduce #(transduce %1 conj [] %2) :eduction-reduce #(reduce conj [] (eduction %1 %2)) :eduction-seq #(seq (eduction %1 %2))
            :into-list #(reverse (into () %1 %2)) :completing #(transduce %1 (completing conj) [] %2) :nested #(into [] (comp cat %1) [%2]) :halved #(let [v (vec %2) h (quot (count v) 2)] (sequence (comp cat %1) [(subvec v 0 h) (subvec v h)]))
            :stream #(clojure.core/stream-into! [] %1 (.stream ^java.util.Collection (vec %2)))  :halt #(let [r (into [] %1 %2)] (is-same r (transduce (comp %1 (halt-when (constantly false))) conj [] %2)))}]
  (defn is-same [a b] (if (= a b) a [:halt-when-differs a b]))
  (dotimes [_ 20000]
    (let [xs (vec (repeatedly (ri 12) #(ri 10))) xs (if (zero? (ri 10)) (vec (range 70)) xs)
          chain (vec (repeatedly (inc (ri 4)) (fn [] (let [k (pick (vec (keys steps)))] (if (with-n k) [k (ri 5)] [k])))))
          xf (fn [] (apply comp (map (fn [[k & a]] (apply (first (steps k)) a)) chain)))
          want (reduce (fn [s [k & a]] (apply (second (steps k)) (concat a [s]))) xs chain) src (pick srcs)]
      (doseq [[w f] ways]
        (let [got (try (f (xf) (src xs)) (catch Throwable t (str t)))]
          (swap! n inc)
          (when-not (= (seq want) (if (string? got) got (seq got))) (when (< (swap! bad inc) 8) (println "BAD" w chain xs "want" want "got" got)))))))
  (println @n "results compared, wrong:" @bad))
(shutdown-agents)
