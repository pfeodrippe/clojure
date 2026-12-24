;; Clojure's collections through the Java collection interfaces, against ArrayList, HashMap, HashSet, TreeMap with the same content (read-only methods)
(println (clojure-version))
(import '[java.util ArrayList HashMap HashSet TreeMap List Map Set Collection Map$Entry Collections Arrays Iterator ListIterator SequencedCollection Comparator] '[java.util.function BiFunction Function Consumer BiConsumer Predicate IntFunction])
(defrecord R2 [a b])
(let [seed (parse-long (or (first *command-line-args*) "1")) rnd (java.util.Random. seed) ri #(.nextInt rnd (int %)) pick #(nth % (ri (count %))) bad (atom {}) n (atom 0)
      tryv (fn [f] (try (f) (catch Throwable t (symbol (.getSimpleName (class t))))))
      chk (fn [k src want got & info] (swap! n inc) (when-not (= want got) (swap! bad update k (fnil conj []) [(.getSimpleName (class src)) src :java want :clojure got info])))
      v #(pick [1 2 3 -1 "a" :k nil 'x 2.5 true])
      it (fn [^Iterator i] (loop [r [] c 0] (if (and (.hasNext i) (< c 50)) (recur (conj r (.next i)) (inc c)) r)))
      lists {:vector vec :subvec #(subvec (into [9 9] %) 2) :list #(apply list %) :lazy #(map identity %) :cons #(if (seq %) (cons (first %) (rest %)) ()) :range-like #(lazy-seq %) :seq #(or (seq (vec %)) ()) :rseq #(or (rseq (vec (reverse %))) ()) :chunked #(or (seq (map identity (vec %))) ()) :mapentry #(if (= 2 (count %)) (clojure.lang.MapEntry/create (first %) (second %)) (vec %)) :array-seq #(or (seq (to-array %)) ()) :queue-seq #(or (seq (into clojure.lang.PersistentQueue/EMPTY %)) ()) :eduction #(sequence (map identity) %)}]
  (dotimes [_ 15000]
    (let [xs (vec (repeatedly (ri (pick [3 8 40])) v)) [ln mk] (pick (vec lists)) ^List c (mk xs) ^List j (ArrayList. ^Collection xs) x (v) i (- (ri 45) 2) k (- (ri 45) 2) ys (vec (repeatedly (ri 4) v)) kk (fn [m] [ln m])
          t (fn [m f] (chk (kk m) c (tryv #(f j)) (tryv #(f c)) x i k ys))]
      (t :size #(.size ^List %)) (t :isEmpty #(.isEmpty ^List %)) (t :contains #(.contains ^List % x)) (t :indexOf #(.indexOf ^List % x)) (t :lastIndexOf #(.lastIndexOf ^List % x)) (t :hashCode #(.hashCode ^List %)) (t :iterator #(it (.iterator ^List %)))
      (chk (kk :equals) c true (.equals c j)) (chk (kk :equals2) c true (.equals j c)) (t :equals-other #(.equals ^List % (ArrayList. ^Collection ys))) (t :containsAll #(.containsAll ^List % ys)) (t :toArray #(vec (.toArray ^List %))) (t :toArray-t #(vec (.toArray ^List % (object-array 3))))
      (t :toArray-type #(class (.toArray ^List % ^"[Ljava.lang.Object;" (make-array Object 0)))) (t :listIterator #(it (.listIterator ^List %))) (t :get #(.get ^List % i)) (t :listIteratorN #(let [l (.listIterator ^List % (max 0 i))] (it l)))
      (t :listIterator-back #(let [^ListIterator l (.listIterator ^List % (.size ^List %))] (loop [r []] (if (.hasPrevious l) (recur (conj r [(.previousIndex l) (.nextIndex l) (.previous l)])) r)))) (t :subList #(vec (.subList ^List % i k))) (t :stream #(vec (.toArray (.stream ^List %)))) (t :parallelStream #(vec (.toArray (.parallelStream ^List %))))
      (t :forEach #(let [a (atom [])] (.forEach ^List % (reify Consumer (accept [_ y] (swap! a conj y)))) @a)) (t :reversed #(vec (.reversed ^List %))) (t :getFirst #(.getFirst ^List %)) (t :getLast #(.getLast ^List %)) (t :copy #(vec (ArrayList. ^Collection %))) (t :listcopy #(let [l (List/copyOf ^Collection %)] (vec l)))
      (t :toString #(let [a (pr-str (vec %))] a)) (t :add #(when (instance? clojure.lang.IPersistentCollection %) nil))
      ;; maps
      (let [m (into {} (repeatedly (ri (pick [3 12 30])) (fn [] [(pick [1 2 3 "a" "b" :k :j nil 'x 2.5 -1 (ri 30)]) (v)]))) ^Map jm (HashMap. ^Map m) mk (pick [:map :hash :record :struct]) ^Map cm (case mk :map m :hash (into (hash-map) m) :record (into (->R2 1 nil) (remove #(#{:a :b} (key %)) m)) :struct m) ^Map jm (if (= mk :record) (doto (HashMap. ^Map m) (.put :a 1) (.put :b nil)) jm)
            q (pick [1 2 "a" :k nil 'zz :a :b 2.5 (ri 30)]) t (fn [k f] (chk [mk k] cm (tryv #(f jm)) (tryv #(f cm)) q))]
        (t :size #(.size ^Map %)) (t :get #(.get ^Map % q)) (t :containsKey #(.containsKey ^Map % q)) (t :containsValue #(.containsValue ^Map % x)) (t :hashCode #(.hashCode ^Map %)) (t :entrySet #(set (map (fn [^Map$Entry e] [(.getKey e) (.getValue e)]) (.entrySet ^Map %)))) (t :entrySet-hash #(.hashCode (.entrySet ^Map %)))
        (t :keySet #(set (.keySet ^Map %))) (t :keySet-hash #(.hashCode (.keySet ^Map %))) (t :keySet-contains #(.contains (.keySet ^Map %) q)) (t :entrySet-contains #(.contains (.entrySet ^Map %) (java.util.AbstractMap$SimpleEntry. q (.get ^Map % q)))) (t :entrySet-size #(.size (.entrySet ^Map %))) (t :values #(frequencies (.values ^Map %))) (t :values-size #(.size (.values ^Map %)))
        (when-not (= mk :record) (chk [mk :equals] cm true (.equals cm jm))) (chk [mk :equals2] cm true (.equals jm cm)) (t :getOrDefault #(.getOrDefault ^Map % q :dflt)) (t :forEach #(let [a (atom {})] (.forEach ^Map % (reify BiConsumer (accept [_ k v] (swap! a assoc k v)))) @a)) (t :isEmpty #(.isEmpty ^Map %)) (t :copy #(into {} (HashMap. ^Map %)))
        (t :entry-equals #(every? (fn [^Map$Entry e] (and (.equals e (java.util.AbstractMap$SimpleEntry. (.getKey e) (.getValue e))) (.equals (java.util.AbstractMap$SimpleEntry. (.getKey e) (.getValue e)) e) (= (.hashCode e) (.hashCode (java.util.AbstractMap$SimpleEntry. (.getKey e) (.getValue e)))))) (.entrySet ^Map %))) (t :entrySet-equals #(.equals (.entrySet ^Map %) (.entrySet jm))))
      ;; sets
      (let [^Set cs (set xs) ^Set js (HashSet. ^Collection xs) t (fn [k f] (chk [:set k] cs (tryv #(f js)) (tryv #(f cs)) x ys))]
        (t :size #(.size ^Set %)) (t :contains #(.contains ^Set % x)) (t :hashCode #(.hashCode ^Set %)) (chk [:set :equals] cs true (.equals cs js)) (chk [:set :equals2] cs true (.equals js cs)) (t :containsAll #(.containsAll ^Set % ys)) (t :toArray #(set (.toArray ^Set %))) (t :toArray-t #(let [a (.toArray ^Set % (object-array 60))] (nth a (.size ^Set %)))) (t :stream #(set (.toArray (.stream ^Set %)))) (t :equals-other #(.equals ^Set % (HashSet. ^Collection ys))))))
  (println @n "calls compared, different:" (reduce + (map count (vals @bad))))
  (doseq [[k v] (sort-by (comp str key) @bad)] (println k (count v) (let [s (pr-str (apply min-key #(count (pr-str %)) (take 50 v)))] (subs s 0 (min 260 (count s)))))))
(shutdown-agents)
