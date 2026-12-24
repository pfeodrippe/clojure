;; no bug expected: sorted collections, set algebra, relational functions, zip, walk, data/diff, compare against simple definitions
(println (clojure-version))
(require '[clojure.set :as set] '[clojure.data :as data] '[clojure.walk :as walk] '[clojure.zip :as zip] '[clojure.string :as str])
(defn seq* [x] (sort x))
(defn group-by* [r] (into {} (map (fn [[k v]] [k (set v)]) (group-by #(select-keys % [:a]) r))))(let [seed (parse-long (or (first *command-line-args*) "1")) rnd (java.util.Random. seed) ri #(.nextInt rnd (int %)) pick #(nth % (ri (count %))) bad (atom {}) n (atom 0)
      chk (fn [k ok & info] (swap! n inc) (when-not ok (swap! bad update k (fnil conj []) info)))
      tryv (fn [f] (try (f) (catch Throwable t (class t))))
      val (fn val [d] (case (ri (if (pos? d) 9 6)) 0 nil 1 (ri 5) 2 (pick ["a" "b" ""]) 3 (pick [:a :b :x/a]) 4 (pick [1.0 2N 1/2 1M]) 5 (pick '[a b x/a]) 6 (vec (repeatedly (ri 4) #(val (dec d)))) 7 (into {} (repeatedly (ri 4) (fn [] [(val 0) (val (dec d))]))) 8 (into #{} (repeatedly (ri 4) #(val (dec d))))))]
  (dotimes [_ 30000]
    ;; sorted maps and sets
    (let [cmp (pick [compare > < #(compare (mod %1 7) (mod %2 7))]) xs (repeatedly (ri 40) #(ri 30)) c (comparator cmp) c (if (= cmp >) (fn [a b] (cond (> a b) -1 (< a b) 1 :else 0)) (if (= cmp <) compare cmp))
          s (reduce (fn [s [op x]] (if (= op 0) (disj s x) (conj s x))) (sorted-set-by cmp) (map (fn [x] [(ri 4) x]) xs))
          model (reduce (fn [m x] (if (some #(zero? (c x %)) m) m (conj m x))) [] (seq s)) k (ri 30)]
      (chk :sorted (= (seq s) (seq (sort c model))) xs (seq s))
      (doseq [[t tn] [[< '<] [<= '<=] [> '>] [>= '>=]]]
        (chk :subseq (= (seq (subseq s t k)) (seq (filter #(t (c % k) 0) s))) s tn k (subseq s t k))
        (chk :rsubseq (= (seq (rsubseq s t k)) (seq (reverse (filter #(t (c % k) 0) s)))) s tn k (rsubseq s t k)))
      (let [k2 (ri 30)] (chk :subseq2 (= (seq (subseq s >= k <= k2)) (seq (filter #(and (>= (c % k) 0) (<= (c % k2) 0)) s))) s k k2 (subseq s >= k <= k2))
                        (chk :rsubseq2 (= (seq (rsubseq s > k < k2)) (seq (reverse (filter #(and (> (c % k) 0) (< (c % k2) 0)) s)))) s k k2 (rsubseq s > k < k2))))
    ;; sets
    (let [a (into #{} (repeatedly (ri 8) #(val 0))) b (into (pick [#{} #{}]) (repeatedly (ri 8) #(val 0))) d (into #{} (repeatedly (ri 8) #(val 0)))]
      (chk :union (= (set/union a b d) (into (into a b) d)) a b d) (chk :inter (= (set/intersection a b d) (set (filter #(and (contains? b %) (contains? d %)) a))) a b d)
      (chk :diff (= (set/difference a b d) (set (remove #(or (contains? b %) (contains? d %)) a))) a b d) (chk :subset (= (set/subset? a b) (every? #(contains? b %) a)) a b) (chk :superset (= (set/superset? a b) (every? #(contains? a %) b)) a b))
    (let [rel (fn [ks] (set (repeatedly (ri 6) (fn [] (into {} (for [k ks] [k (ri 3)])))))) r1 (rel [:a :b]) r2 (rel [:b :c]) r3 (rel [:d])]
      (chk :join (= (set/join r1 r2) (set (for [x r1 y r2 :when (= (:b x) (:b y))] (merge x y)))) r1 r2) (chk :join-empty-common (= (set/join r1 r3) (set (for [x r1 y r3] (merge x y)))) r1 r3 (set/join r1 r3))
      (chk :join-kmap (= (set/join r1 r2 {:a :c}) (set (for [x r1 y r2 :when (= (:a x) (:c y))] (if (<= (count r1) (count r2)) (merge x y) (merge y x))))) r1 r2) ; bug 39: the larger one wins
      (chk :index (= (set/index r1 [:a]) (group-by* r1)) r1)
      (chk :rename (= (set/rename r1 {:a :z}) (set (map #(-> % (assoc :z (:a %)) (dissoc :a)) r1))) r1) (chk :rename-swap (= (set/rename-keys {:a 1 :b 2} {:a :b :b :a}) {:b 1 :a 2}))
      (chk :project (= (set/project r1 [:a]) (set (map #(select-keys % [:a]) r1))) r1))
    ;; data/diff: both + only-a = a for maps
    (let [a (val 2) b (val 2) [oa ob both] (tryv #(data/diff a b))]
      (when (and (map? a) (map? b)) (chk :diff-same (= (= a b) (and (nil? oa) (nil? ob))) a b [oa ob both]))
      (when (= a b) (chk :diff-eq (and (nil? oa) (nil? ob) (= both a)) a b [oa ob both])))
    ;; walk and zip keep the value
    (let [x (val 3)] (chk :walk (= x (walk/postwalk identity x) (walk/prewalk identity x)) x)
      (chk :replace (= (walk/postwalk-replace {:a :zz} x) (walk/prewalk-replace {:a :zz} x)) x)
      (when (vector? x) (let [z (zip/vector-zip x)] (chk :zip (= x (zip/root (loop [z z] (if (zip/end? z) z (recur (zip/next z)))))) x)
                             (let [nodes (map zip/node (take-while (complement zip/end?) (iterate zip/next z)))] (chk :zip-nodes (= (map pr-str nodes) (map pr-str (tree-seq vector? seq x))) x))
                             (let [leaves (fn [v] (filter (complement vector?) (tree-seq vector? seq v))) z2 (loop [z z] (if (zip/end? z) z (recur (zip/next (if (= 1 (zip/node z)) (zip/remove z) z)))))] (when (not= x 1) (chk :zip-remove (= (map pr-str (leaves (zip/root z2))) (map pr-str (remove #(= 1 %) (leaves x)))) x (zip/root z2)))))))
    ;; strings
    (let [s (apply str (repeatedly (ri 12) #(pick ["a" "b" "," " " "\n" "\r\n" "A"]))) ]
      (chk :split-join (= (str/replace s #"," "") (apply str (str/split s #","))) s) (chk :trim (= (str/trim s) (str/triml (str/trimr s))) s) (chk :split-lines (= (str/split-lines s) (vec (str/split s #"\r?\n"))) s)
      (let [f (pick ["a" "," "ab" "A"])] (chk :index (= (str/index-of s f) (first (filter #(str/starts-with? (subs s %) f) (range (inc (count s)))))) s f) (chk :last-index (= (str/last-index-of s f) (last (filter #(str/starts-with? (subs s %) f) (range (inc (count s)))))) s f)
        (chk :replace-first (= (str/replace-first s f "$1\\") (if-let [i (str/index-of s f)] (str (subs s 0 i) "$1\\" (subs s (+ i (count f)))) s)) s f) (chk :replace-str (= (str/replace s f "$1") (.replace ^String s ^CharSequence f "$1")) s f) (chk :replace-fn (= (str/replace s (re-pattern f) (fn [m] (str "$" m "\\"))) (str/replace s f (str "$" f "\\"))) s f)))
    ;; seq functions with a simple meaning
    (let [x (vec (repeatedly (ri 12) #(ri 6))) k (inc (ri 4)) st (inc (ri 4))]
      (chk :partition (= (partition k st [:p :q] x) (let [g (fn g [v] (when (seq v) (let [p (take k v)] (if (= k (count p)) (cons p (g (drop st v))) (list (take k (concat p [:p :q])))))))] (or (g x) ()))) x k st)
      (chk :split-at (= (split-at k x) [(take k x) (drop k x)] (splitv-at k x)) x k) (chk :take-last (= (take-last k x) (seq (drop (- (count x) k) x))) x k) (chk :drop-last (= (drop-last k x) (take (- (count x) k) x)) x k)
      (chk :freq (= (frequencies x) (into {} (map (fn [[a b]] [a (count b)]) (group-by identity x)))) x) (chk :interleave (= (interleave x (range k)) (mapcat vector x (range k))) x k) (chk :max-key (or (empty? x) (= (apply max-key - x) (apply min x))) x)
      (chk :sort (= (sort x) (seq* (into-array (sort-by - (reverse (sort-by - x)))))) x) (chk :nth (= (map #(nth (seq x) % :no) (range 14)) (map #(get x % :no) (range 14))) x) (chk :reductions (= (reductions + 0 x) (map #(reduce + 0 (take % x)) (range (inc (count x))))) x)
      (chk :part-by (= x (apply concat (partition-by odd? x))) x) (chk :rseq (= (rseq x) (seq (reverse x))) x) (chk :tree (= (flatten [x [x]]) (concat x x)) x)))
  (println @n "checks, wrong:" (reduce + (map count (vals @bad))) (update-vals @bad count))
  (doseq [[k v] @bad] (println k (first v))))
