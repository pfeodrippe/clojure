;; iterator-seq shared by threads: double-checked locking on plain fields (IteratorSeq.java:47-66)
(println (clojure-version) (System/getProperty "os.arch") (System/getProperty "java.vm.version"))
(set! *warn-on-reflection* true)
(deftype Box [^:unsynchronized-mutable a ^:unsynchronized-mutable b] clojure.lang.IDeref (deref [_] (if (and (identical? a :a) (identical? b :b)) 0 1)))
(definterface I (^long chk []))
(let [secs (parse-long (or (first *command-line-args*) "30")) end (+ (System/nanoTime) (* secs 1000000000))
      pool (java.util.concurrent.Executors/newFixedThreadPool 4) n 2000
      chk (fn [^java.util.ArrayList x] (try (if (and (= 1 (.size x)) (some? (.get x 0))) 0 1) (catch Throwable _ 1)))
      mk-iter (fn [mk] (let [i (volatile! 0)] (reify java.util.Iterator (hasNext [_] (< (long @i) n)) (next [_] (vswap! i inc) (mk)))))
      kinds {:array-list [#(doto (java.util.ArrayList.) (.add "x")) chk]
             :lazy-seq [#(lazy-seq (list 1)) (fn [x] (if (seq x) 0 1))]}]
  (doseq [[k [mk ck]] kinds]
    (let [bad (atom 0) rounds (atom 0) end (+ (System/nanoTime) (* secs 1000000000))]
      (while (< (System/nanoTime) end)
        (let [s (iterator-seq (mk-iter mk)) gate (java.util.concurrent.CyclicBarrier. 4)
              ;; plain IteratorSeq, not the chunked one
              s (clojure.lang.IteratorSeq/create (mk-iter mk))]
          (run! #(.get ^java.util.concurrent.Future %)
                (doall (for [_ (range 4)] (.submit pool ^Callable (fn [] (.await gate) (loop [s s c 0] (if s (recur (next s) (+ c (long (ck (first s))))) (when (pos? c) (swap! bad + c)))))))))
          (swap! rounds inc)))
      (println k "elements read" (* 4 n @rounds) "seen half built" @bad)))
  (.shutdown pool))
(shutdown-agents)
