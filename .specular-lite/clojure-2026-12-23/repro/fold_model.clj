;; clojure.core.reducers and iteration against plain seq functions
(println (clojure-version))
(require '[clojure.core.reducers :as r])
(let [seed (parse-long (or (first *command-line-args*) "1")) rnd (java.util.Random. seed) ri #(long (.nextInt rnd (int %))) pick #(nth % (ri (count %))) bad (atom {}) n (atom 0)
      chk (fn [k want f & info] (swap! n inc) (let [g (try (f) (catch Throwable t (str t)))] (when-not (= want g) (swap! bad update k (fnil conj []) [info :want want :got g]))))
      steps [[#(r/map inc %) #(map inc %)] [#(r/filter odd? %) #(filter odd? %)] [#(r/remove odd? %) #(remove odd? %)] [#(r/mapcat (fn [x] [x x]) %) #(mapcat (fn [x] [x x]) %)] [#(r/flatten (r/map (fn [x] [x [x]]) %)) #(mapcat (fn [x] [x x]) %)] [#(r/map identity %) identity]]
      ends [[#(r/take 7 %) #(take 7 %)] [#(r/drop 5 %) #(drop 5 %)] [#(r/take-while (fn [x] (< x 40)) %) #(take-while (fn [x] (< x 40)) %)] [identity identity] [identity identity]]]
  (dotimes [_ 6000]
    (let [xs (vec (repeatedly (pick [0 1 2 5 31 32 33 100 (ri 1500)]) #(ri 60))) ch (repeatedly (ri 4) #(pick steps)) [e1 e2] (pick ends) src (pick [vec #(apply list %) #(subvec (into [1 2] %) 2) #(map identity %) #(into (vector-of :long) %)])
          rr #(e1 (reduce (fn [c [f]] (f c)) (src xs) ch)) want (e2 (reduce (fn [c [_ f]] (f c)) xs ch)) g (inc (ri 40))]
      (chk :into (vec want) #(into [] (rr)) xs) (chk :fold+ (reduce + want) #(r/fold + (rr))) (chk :fold-n (vec want) #(r/fold g (r/monoid into vector) conj (rr)) g) (chk :foldcat (seq want) #(seq (r/foldcat (rr)))) (chk :reduce (reduce + 5 want) #(r/reduce + 5 (rr))) (chk :foldcat-count (count want) #(count (r/foldcat (rr))))
      (let [m (into (if (zero? (ri 5)) {nil 1} {}) (zipmap (repeatedly (pick [0 5 9 200 2000]) #(ri 100000)) (range))) m (pick [m (into {} m) (apply dissoc m (take (ri 50) (keys m)))])]
        (chk :map-fold (into {} m) #(r/fold g (r/monoid merge hash-map) (fn [a k v] (assoc a k v)) m) (count m)) (chk :map-sum (reduce + (vals m)) #(r/fold g + (fn [a k v] (+ a v)) m)) (chk :map-red (reduce + (vals m)) #(r/reduce (fn [a k v] (+ a v)) 0 m)) (chk :map-rmap (reduce + (map inc (vals m))) #(r/fold + (r/map (fn [k v] (inc v)) m))) (chk :map-foldcat (frequencies (vals m)) #(frequencies (into [] (r/foldcat (r/map (fn [k v] v) m))))))
      ;; iteration: pages
      (let [pages (vec (repeatedly (ri 6) #(vec (repeatedly (ri 4) (fn [] (ri 9)))))) calls (atom []) step (fn [k] (swap! calls conj k) (let [k (or k 0)] {:items (get pages k) :next (when (< (inc k) (count pages)) (inc k)) :ok (< k (count pages))}))
            it #(iteration step :kf :next :vf :items :somef :ok)]
        (chk :iter-seq (seq pages) #(seq (it))) (chk :iter-red pages #(into [] (it))) (chk :iter-cat (vec (mapcat identity pages)) #(into [] cat (it))) (chk :iter-init (vec (rest pages)) #(into [] (iteration step :kf :next :vf :items :somef :ok :initk 1)))
        (chk :iter-take (vec (take 2 pages)) #(do (reset! calls []) (into [] (take 2) (it)))) (chk :iter-calls (max 1 (min 2 (count pages))) #(count @calls)) (chk :iter-lazy 1 #(do (reset! calls []) (first (seq (it))) (count @calls))))))
  (println @n "checks, wrong:" (reduce + (map count (vals @bad)))) (doseq [[k v] @bad] (println k (count v) (let [s (pr-str (apply min-key #(count (pr-str %)) (take 200 v)))] (subs s 0 (min 400 (count s)))))))
(shutdown-agents)
