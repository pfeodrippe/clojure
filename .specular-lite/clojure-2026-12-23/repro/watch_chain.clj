;; Watches must see every change once, as [old new] pairs that form one chain from the first to the last value; also add-watch/remove-watch and validators while other threads change the reference.  watch_chain.clj SEED ROUNDS
(println (clojure-version))
(def seed (parse-long (or (first *command-line-args*) "1"))) (def rounds (parse-long (or (second *command-line-args*) "2000")))
(def bad (atom {})) (defn note [k x] (swap! bad update k (fn [[c y]] [(inc (or c 0)) (or y x)])))
(def total (atom 0)) (def ^:dynamic vv nil)
(defn chain? [start end pairs] (let [m (into {} pairs)] (and (= (count m) (count pairs)) (loop [x start n 0] (if (and (contains? m x) (<= n (count pairs))) (recur (m x) (inc n)) (and (= x end) (= n (count pairs))))))))
(def kinds
  {:atom [#(atom [0 0]) (fn [a f] (swap! a f))] :atom-vals [#(atom [0 0]) (fn [a f] (swap-vals! a f))] :atom-cas [#(atom [0 0]) (fn [a f] (loop [] (let [o @a] (when-not (compare-and-set! a o (f o)) (recur)))))]
   :atom-reset-vals [#(atom [0 0]) (fn [a f] (reset-vals! a (f nil)))] :volatile-free-var [#(do (.setDynamic (intern 'user (gensym "w") [0 0]) false)) (fn [v f] (alter-var-root v f))]
   :ref-alter [#(ref [0 0]) (fn [r f] (dosync (alter r f)))] :ref-commute [#(ref [0 0]) (fn [r f] (dosync (commute r f)))] :ref-set [#(ref [0 0]) (fn [r f] (dosync (ref-set r (f nil))))] :ref-twice [#(ref [0 0]) (fn [r f] (dosync (alter r (fn [x] (f x))) (alter r (fn [x] (f x)))))]
   :agent [#(agent [0 0]) (fn [a f] (send a f))] :agent-off [#(agent [0 0]) (fn [a f] (send-off a f))]})
(dotimes [i rounds]
  (doseq [[k [mk change]] kinds]
    (let [r (mk) seen (java.util.concurrent.ConcurrentLinkedQueue.) other (java.util.concurrent.ConcurrentLinkedQueue.) n 12 ids (java.util.concurrent.atomic.AtomicLong.) start @r go (java.util.concurrent.CountDownLatch. 1)
          _ (add-watch r :all (fn [key rr o nn] (when-not (and (= key :all) (identical? rr r)) (note [k :args] key)) (.add seen [o nn])))
          ths (mapv (fn [t] (doto (Thread. (fn [] (.await go) (dotimes [j n] (change r (fn [_] [t (.incrementAndGet ids)]))))) .start)) (range 3))
          w (doto (Thread. (fn [] (.await go) (dotimes [j 6] (add-watch r [:w j] (fn [_ _ o nn] (.add other [o nn]))) (set-validator! r (if (even? j) vector? nil)) (remove-watch r [:w j])))) .start)]
      (.countDown go) (run! #(.join ^Thread %) (conj ths w)) (when (instance? clojure.lang.Agent r) (await r))
      (let [pairs (vec (if (instance? clojure.lang.Agent r) (remove (fn [[o nn]] (identical? o nn)) seen) seen))] ; await sends an action of its own that changes nothing
        (swap! total + (count pairs))
        (when-not (= (count pairs) (* 3 n)) (note [k :count] (count pairs)))
        (when-not (chain? start @r pairs) (note [k :chain] [start @r (vec (filter (fn [[a b]] (= a b)) pairs)) pairs]))
        (when (and (instance? clojure.lang.Agent r) (not= (map second (butlast pairs)) (map first (rest pairs)))) (note [k :order] (take 6 pairs)))
        (when-not (every? (set pairs) other) (note [k :other-watch] (first (remove (set pairs) other))))
        (when-not (= [:all] (keys (.getWatches ^clojure.lang.IRef r))) (note [k :watches-left] (keys (.getWatches ^clojure.lang.IRef r))))))))
(println rounds "rounds," @total "changes; wrong:") (doseq [[k v] (sort-by str @bad)] (println " " k (let [s (pr-str v)] (subs s 0 (min 260 (count s)))))) (shutdown-agents)
