;; no bug expected: many threads walk one shared lazy seq (map over a lazy seq, chunked and not, keep, mapcat, iterate, eduction seq)
(println (clojure-version))
(defn walk [s] (loop [s (seq s) h 0 n 0] (if s (recur (next s) (unchecked-add (unchecked-multiply 31 h) (long (first s))) (inc n)) [n h])))
(def mks {:map #(map inc (range 200)) :unchunked #(map inc (take 200 (iterate inc 0))) :keep #(keep (fn [x] (when (odd? x) x)) (range 400)) :mapcat #(mapcat (fn [x] (list x x)) (range 100))
          :seq #(sequence (map inc) (range 200)) :eduction #(seq (eduction (map inc) (range 200))) :tree #(filter number? (tree-seq coll? seq [[1 2 [3 4]] (range 100)])) :cycle #(take 200 (cycle [1 2 3])) :partition #(map count (partition-all 3 (range 200)))
          :vector-rest #(rest (vec (range 200))) :long-range #(range 200) :iterator #(iterator-seq (.iterator ^Iterable (java.util.ArrayList. ^java.util.Collection (range 200))))})
(let [p (java.util.concurrent.Executors/newFixedThreadPool 4) end (+ (System/nanoTime) 8000000000) bad (atom {}) n (atom 0)]
  (while (< (System/nanoTime) end)
    (doseq [[k mk] mks]
      (let [s (mk) want (walk (mk)) g (java.util.concurrent.CyclicBarrier. 4) r (mapv deref (mapv (fn [_] (.submit p ^Callable (fn [] (.await g) (walk s)))) (range 4)))]
        (swap! n inc) (when-not (every? #(= want %) r) (swap! bad update k (fnil inc 0))))))
  (.shutdown p)
  (println "shared seqs" @n "wrong" @bad))
(shutdown-agents)
