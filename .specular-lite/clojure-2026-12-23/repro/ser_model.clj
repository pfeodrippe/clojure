;; Java serialization of Clojure's data types: write, read back, compare; also of values derived from them
(println (clojure-version))
(import '[java.io ByteArrayOutputStream ObjectOutputStream ByteArrayInputStream ObjectInputStream])
(defrecord Rec [a b])
(defstruct st :x :y)
(defn ser ^bytes [x] (let [b (ByteArrayOutputStream.)] (with-open [o (ObjectOutputStream. b)] (.writeObject o x)) (.toByteArray b)))
(defn de [b] (with-open [i (ObjectInputStream. (ByteArrayInputStream. b))] (.readObject i)))
(def cases
  '{nil nil long 1 bigint 5N ratio 1/2 dec 1.5M kw :a kwns :a/b sym 'a/b symm (with-meta 'a {:m 1}) char \a str "x" uuid #uuid "00000000-0000-0000-0000-000000000001" inst #inst "2020" re (str #"a.c")
    vec [1 2 3] vec100 (vec (range 100)) vecm ^{:m 1} [1] subvec (subvec [1 2 3 4] 1 3) subvecm (with-meta (subvec [1 2 3] 1) {:m 1}) list '(1 2) empty () lazy (map inc [1 2]) lazyu (map inc (range 100)) cons (cons 1 [2]) concat (concat [1] [2]) range (range 10) range1 (range 1 10 2) ranged (range 0.0 2.0 0.5) rangebig (range 1N 5N)
    repeat (repeat 3 :a) cycle (take 3 (cycle [1 2])) iterate (take 3 (iterate inc 1)) seqv (seq [1 2 3]) nextv (next (range 40)) dropv (drop 3 (vec (range 100))) seqm (seq {:a 1}) keysm (keys {:a 1 :b 2}) valsm (vals {:a 1}) seqs (seq #{1 2}) sseq (seq (sorted-map 1 2 3 4)) skeys (keys (sorted-map 1 2)) rseq (rseq [1 2 3]) srseq (rseq (sorted-set 1 2 3)) strseq (seq "abc") arrseq (seq (into-array [1 2])) intarr (seq (int-array [1 2])) entry (first {:a 1}) entrykey (find {:a 1} :a)
    map {:a 1} map20 (zipmap (range 20) (range)) mapm (with-meta {:a 1} {:m 1}) hashm (hash-map nil 1 :a 2) set #{1 2} set20 (set (range 20)) smap (sorted-map 1 2) sset (sorted-set 3 1 2) queue (into clojure.lang.PersistentQueue/EMPTY [1 2 3]) emptyq clojure.lang.PersistentQueue/EMPTY
    vecof (vector-of :int 1 2 3) vecof100 (into (vector-of :long) (range 100)) vecofseq (seq (vector-of :int 1 2)) rec (->Rec 1 2) recext (assoc (->Rec 1 2) :c 3) recm (with-meta (->Rec 1 2) {:m 1}) struct (struct st 1 2) var #'clojure.core/inc ns (find-ns 'clojure.core) reduced (reduced 1) exinfo (ex-info "m" {:a 1}) tagged (tagged-literal 'a 1) rcond (reader-conditional '(:clj 1) false)
    partition (partition 2 [1 2 3 4]) partall (partition-all 2 [1 2 3]) interp (interpose 1 [1 2]) distinct (distinct [1 1 2]) sorted (sort [2 1]) revs (reverse [1 2]) lazycat (lazy-cat [1] [2]) xf (sequence (map inc) [1 2]) educ (seq (eduction (map inc) [1 2])) iterseq (iterator-seq (.iterator [1 2])) enumseq (enumeration-seq (java.util.Collections/enumeration [1 2])) fileseq (map str [1]) reseq (re-seq #"." "ab") lines (line-seq (java.io.BufferedReader. (java.io.StringReader. "a\nb"))) resultnested {:a [1 {:b #{(range 3)}}]}
    sbygt (sorted-set-by > 1 2 3) sbyc (sorted-map-by compare 1 2) atom (atom 1) delay (delay 1) fnc inc unbound (clojure.lang.Var/create) bean (bean (java.util.Date.)) volatile (volatile! 1) kwcmp (sorted-map :b 1 :a 2) memmap (group-by odd? [1 2 3]) chunk (chunk-first (seq [1 2 3])) minkey (min-key :a {:a 1} {:a 2}) case (mapv vector [1 2]) ifn (juxt inc) metaf (with-meta inc {:a 1}) treemap (into (sorted-map) (zipmap (range 100) (range)))})
(doseq [[n form] (sort-by (comp str key) cases)]
  (let [x (eval form) [r t] (try (let [y (de (ser x))] [(cond (not= x y) :NOT-EQUAL (not= (hash x) (hash y)) :HASH (not= (meta x) (meta y)) :META (not= (class x) (class y)) (str "class " (.getSimpleName (class x)) " -> " (.getSimpleName (class y)))
                                                            (and (or (keyword? x) (var? x) (= n 'emptyq)) (not (identical? x y))) :IDENTITY (and (coll? x) (not= (conj x (first x)) (conj y (first x)))) :CONJ :else :ok) y]) (catch Throwable e [(str (.getSimpleName (class e)) " " (ex-message e)) nil]))]
    (when-not (= r :ok) (println " " n (class x) "->" r))))
(println (count cases) "kinds")
