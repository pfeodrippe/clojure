;; no bug expected: random operations on records (with and without extra keys) and struct maps against plain maps
(println (clojure-version))
(defrecord Pt [x y z])
(defrecord Hinted [^long x ^double y z])
(def base (create-struct :x :y :z))
(let [seed (parse-long (or (first *command-line-args*) "1")) rnd (java.util.Random. seed) ri #(long (.nextInt rnd (int %))) pick #(nth % (ri (count %))) bad (atom {}) n (atom 0)
      chk (fn [k ok & info] (swap! n inc) (when-not ok (swap! bad update k (fnil conj []) info)))
      ks [:x :y :z :a :b nil "x" 'x 1 false] v #(pick [1 2 nil false "s" :k [1]])
      tryv (fn [f] (try (f) (catch Throwable t (class t)))) plain (fn [r] (if (map? r) (into {} r) r))]
  (dotimes [_ 60000]
    (let [kind (pick [:pt :hinted :struct]) m0 (case kind :hinted {:x (ri 9) :y (double (ri 9)) :z (v)} {:x (v) :y (v) :z (v)}) r0 (case kind :pt (map->Pt m0) :hinted (map->Hinted m0) :struct (struct base (:x m0) (:y m0) (:z m0)))
          ops (repeatedly (ri 8) (fn [] (let [k (pick ks) k (if (= kind :hinted) (pick [:z :a :b nil "x"]) k)] (case (ri 8) (0 1 2) [:assoc k (v)] 3 [:dissoc-ext (pick [:a :b nil "x" 1])] 4 [:merge {(pick [:z :a]) (v) (pick [:b nil]) (v)}] 5 [:conj [k (v)]] 6 [:meta (v)] 7 [:update k]))))
          step (fn [m [op k x]] (case op :assoc (assoc m k x) :dissoc-ext (if (contains? #{:x :y :z} k) m (dissoc m k)) :merge (merge m k) :conj (conj m k) :meta (with-meta m {:m k}) :update (update m k (fn [o] [o]))))
          r (reduce step r0 ops) m (reduce step m0 ops) k (pick ks)]
      (chk :same (= m (plain r)) kind m0 ops r) (chk :count (= (count m) (count r) (count (seq r))) kind ops r) (chk :get (= (get m k :no) (get r k :no)) k r) (chk :contains (= (contains? m k) (contains? r k)) k r) (chk :find (= (find m k) (find r k)) k r)
      (when (keyword? k) (chk :kw (= (k m :no) (k r :no)) k r) (chk :kw1 (= (k m) (k r)) k r))
      (chk :kv (= (reduce-kv (fn [a k v] (assoc a k v)) {} r) m) r) (chk :keys (= (set (keys r)) (set (keys m))) r) (chk :zip (= (zipmap (keys r) (vals r)) m) r) (chk :meta (= (meta r) (meta m)) r) (chk :iter (= (into {} (iterator-seq (.iterator ^Iterable r))) m) r)
      (chk :sel (= (select-keys r ks) (select-keys m ks)) r) (chk :upd (= (update-vals r str) (update-vals m str)) r) (chk :updk (= (update-keys r str) (update-keys m str)) r) (chk :empty? (= (empty? r) (empty? m)) r)
      (chk :hash-stable (= (hash r) (hash (reduce step r0 ops))) r) (chk :eq (= r (reduce step r0 ops)) r) (chk :java-hash (= (.hashCode ^Object r) (.hashCode ^Object (reduce step r0 ops))) r)
      (chk :destr (= (let [{:keys [x y a] :or {a 7} :strs [z] :as all} r] [x y a z (plain all)]) (let [{:keys [x y a] :or {a 7} :strs [z] :as all} m] [x y a z all])) r)
      (when-not (= kind :struct) (let [d (dissoc r :x)] (chk :dissoc-basis (= (plain d) (dissoc m :x)) r d) (do (chk :dissoc-map (not (record? d)) d) (chk :dissoc-meta (= (meta d) (meta r)) r d))))
      (when-not (= kind :struct) (chk :not= (not= r m) r) (when (every? keyword? (keys r)) (chk :read (= r (binding [*data-readers* {}] (read-string (binding [*print-length* nil] (pr-str r))))) r)))
      (when (= kind :struct) (chk :st= (and (= r m) (= m r) (= (hash r) (hash m))) r m))))
  (println @n "checks, wrong:" (reduce + (map count (vals @bad)))) (doseq [[k v] @bad] (println k (count v) (let [s (pr-str (apply min-key #(count (pr-str %)) (take 200 v)))] (subs s 0 (min 400 (count s)))))))
