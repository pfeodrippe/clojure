;; No injected pauses. Several threads each extend the same protocol, each to a different class.
(println "clojure" (clojure-version))
(defprotocol P (foo [x]) (bar [x]) (baz [x]))
(def samples ["s" 1 1.5 \c])
(def rounds (Long/parseLong (or (first *command-line-args*) "20000")))
(defn fresh! [] (-reset-methods (alter-var-root #'P assoc :impls {})))
(let [bad (atom []) pool (java.util.concurrent.Executors/newFixedThreadPool (count samples))]
  (dotimes [i rounds]
    (fresh!)
    (let [gate (java.util.concurrent.CyclicBarrier. (count samples))
          fs (doall (for [x samples]
               (.submit pool ^Callable (fn [] (.await gate)
                                         (extend (class x) P {:foo (fn [_] :ok) :bar (fn [_] :ok) :baz (fn [_] :ok)})))))]
      (run! deref fs)
      ;; every extend call has returned
      (let [r (for [m [#'foo #'bar #'baz] x samples]
                (try (@m x) (catch IllegalArgumentException e (ex-message e))))]
        (when-not (every? #{:ok} r)
          (swap! bad conj {:extends? (mapv #(extends? P (class %)) samples) :failing-calls (vec (remove #{:ok} r))})))))
  (println "rounds" rounds "| rounds where a finished extension is unusable:" (count @bad))
  (println "example" (first @bad))
  (.shutdown pool))
(shutdown-agents)
