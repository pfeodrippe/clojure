;; zippers against a model that edits the plain tree by path; clojure.math, bit and unchecked functions against Java; parse-* against Java.  zip_model.clj SEED ROUNDS
(println (clojure-version))
(require '[clojure.zip :as z] '[clojure.math :as m])
(def ^java.util.Random rnd (java.util.Random. (parse-long (or (first *command-line-args*) "1"))))
(defn ri [n] (.nextInt rnd (int n)))
(def rounds (parse-long (or (second *command-line-args*) "20000")))
(def bad (atom {})) (def n (atom 0))
(defn chk [k info got want] (swap! n inc) (when (not= got want) (swap! bad update k (fn [[c b]] [(inc (or c 0)) (if (or (nil? b) (< (count (pr-str info)) (count (pr-str (b 0))))) [info :got got :want want] b)]))))
(def ctr (atom 100))
(defn tree [d] (if (or (zero? d) (zero? (ri 3))) (ri 9) (vec (repeatedly (ri 4) #(tree (dec d))))))
(defn at [t p] (reduce nth t p))
(defn upd [t p f] (if (empty? p) (f t) (update t (first p) upd (rest p) f)))
(defn insv [v i x] (into (conj (subvec v 0 i) x) (subvec v i))) (defn delv [v i] (into (subvec v 0 i) (subvec v (inc i))))
;; preorder list of paths = z/next order
(defn paths [t p] (cons p (when (vector? t) (mapcat #(paths (nth t %) (conj p %)) (range (count t))))))
(defn step [t p op]
  (let [x (at t p) par (when (seq p) (pop p)) i (peek p) sib (when par (count (at t par))) id (swap! ctr inc) ps (delay (vec (paths t []))) k (delay (.indexOf ^java.util.List @ps p))]
    (case op
      :down [(if (and (vector? x) (seq x)) [t (conj p 0)] nil) z/down] :up [(if par [t par] nil) z/up] :right [(if (and par (< (inc i) sib)) [t (conj par (inc i))] nil) z/right] :left [(if (and par (pos? i)) [t (conj par (dec i))] nil) z/left]
      :rightmost [(if par [t (conj par (dec sib))] [t p]) z/rightmost] :leftmost [(if par [t (conj par 0)] [t p]) z/leftmost]
      :replace [[(upd t p (constantly id)) p] #(z/replace % id)] :edit [[(upd t p #(vector % id)) p] #(z/edit % vector id)]
      :insert-left [(if par [(upd t par #(insv % i id)) (conj par (inc i))] :ex) #(z/insert-left % id)] :insert-right [(if par [(upd t par #(insv % (inc i) id)) p] :ex) #(z/insert-right % id)]
      :insert-child [(if (vector? x) [(upd t p #(insv % 0 id)) p] :ex) #(z/insert-child % id)] :append-child [(if (vector? x) [(upd t p #(conj % id)) p] :ex) #(z/append-child % id)]
      :next [(if (< (inc @k) (count @ps)) [t (@ps (inc @k))] :end) z/next] :prev [(if (pos? @k) [t (@ps (dec @k))] nil) z/prev]
      :remove [(if par (let [prev (@ps (dec @k))] [(upd t par #(delv % i)) prev]) :ex) z/remove])))
(def ops [:down :down :up :right :right :left :rightmost :leftmost :replace :edit :insert-left :insert-right :insert-child :append-child :next :next :next :prev :remove])
(dotimes [_ rounds]
  (let [t0 (let [t (tree 3)] (if (vector? t) t [t]))]
    (loop [loc (z/vector-zip t0) t t0 p [] log [] i 0]
      (when (< i 14)
        (let [op (ops (ri (count ops))) [want f] (step t p op) log (conj log op) got (try (f loc) (catch Exception _ :ex))]
          (cond (and (= :ex want) (empty? p) (#{:insert-left :insert-right :remove} op)) nil ; known, CLJ-2762: after an edit at the top these don't throw
                (or (nil? want) (= :ex want)) (do (chk [:zip op] [t0 log] got want) (recur loc t p (pop log) (inc i)))
                (= :end want) (do (chk [:zip :end] [t0 log] [(z/end? got) (z/node got)] [true t]) (recur loc t p (pop log) (inc i)))
                (or (nil? got) (= :ex got)) (chk [:zip op] [t0 log] got want)
                :else (let [[t2 p2] want] (chk [:zip op] [t0 log] [(z/root got) (z/node got) (vec (z/lefts got)) (vec (z/rights got)) (count (z/path got))]
                                                   [t2 (at t2 p2) (if (seq p2) (subvec (at t2 (pop p2)) 0 (peek p2)) []) (if (seq p2) (subvec (at t2 (pop p2)) (inc (peek p2))) []) (count p2)])
                            (recur got t2 p2 log (inc i)))))))))
;; clojure.math, bit-* and unchecked-* , called through a var (boxed) and compiled inline, against Java
(def lgs [0 1 -1 2 3 7 31 32 33 63 64 65 -5 255 256 Integer/MAX_VALUE Integer/MIN_VALUE Long/MAX_VALUE Long/MIN_VALUE (inc Long/MIN_VALUE) (long 1e17)])
(def dbls [0.0 -0.0 1.0 -1.0 0.5 2.5 -2.5 1e-320 1e308 ##Inf ##-Inf ##NaN m/PI 1e17 0.1])
(defn sm [f & a] (try (let [r (apply f a)] (if (double? r) (Double/doubleToLongBits r) r)) (catch ArithmeticException _ :arith) (catch IllegalArgumentException _ :iae)))
(defmacro both [k args f java] `(let [jf# (fn ~args ~java) vf# ~f inl# (fn ~args (~f ~@args))] (fn [& xs#] (chk [~k] xs# (apply sm (deref (resolve '~f)) xs#) (apply sm jf# xs#)) (chk [~k :inline] xs# (apply sm inl# xs#) (apply sm jf# xs#)))))
(def l2 [(both :floor-div [^long a ^long b] m/floor-div (Math/floorDiv a b)) (both :floor-mod [^long a ^long b] m/floor-mod (Math/floorMod a b)) (both :add-exact [^long a ^long b] m/add-exact (Math/addExact a b)) (both :sub-exact [^long a ^long b] m/subtract-exact (Math/subtractExact a b)) (both :mul-exact [^long a ^long b] m/multiply-exact (Math/multiplyExact a b))
         (both :shl [^long a ^long b] bit-shift-left (.longValue (.shiftLeft (biginteger a) (int (bit-and b 63))))) (both :shr [^long a ^long b] bit-shift-right (.longValue (.shiftRight (biginteger a) (int (bit-and b 63))))) (both :ushr [^long a ^long b] unsigned-bit-shift-right (Long/divideUnsigned (if (zero? (bit-and b 63)) a (Long/divideUnsigned a 2)) (if (zero? (bit-and b 63)) 1 (.longValue (.shiftLeft BigInteger/ONE (int (dec (bit-and b 63))))))))
         (both :xor [^long a ^long b] bit-xor (.longValue (.xor (biginteger a) (biginteger b)))) (both :and-not [^long a ^long b] bit-and-not (.longValue (.andNot (biginteger a) (biginteger b)))) (both :uadd [^long a ^long b] unchecked-add (.longValue (.add (biginteger a) (biginteger b)))) (both :usub [^long a ^long b] unchecked-subtract (.longValue (.subtract (biginteger a) (biginteger b)))) (both :umul [^long a ^long b] unchecked-multiply (.longValue (.multiply (biginteger a) (biginteger b))))
         (both :test [^long a ^long b] bit-test (.testBit (biginteger a) (int (bit-and b 63)))) (both :set [^long a ^long b] bit-set (.longValue (.setBit (biginteger a) (int (bit-and b 63))))) (both :clear [^long a ^long b] bit-clear (.longValue (.clearBit (biginteger a) (int (bit-and b 63))))) (both :flip [^long a ^long b] bit-flip (.longValue (.flipBit (biginteger a) (int (bit-and b 63)))))])
(doseq [f l2 a (concat lgs (repeatedly 40 #(.nextLong rnd))) b lgs] (f a b))
(def l1 [(both :not [^long a] bit-not (- -1 a)) (both :uinc [^long a] unchecked-inc (.longValue (.add (biginteger a) BigInteger/ONE))) (both :udec [^long a] unchecked-dec (.longValue (.subtract (biginteger a) BigInteger/ONE))) (both :uneg [^long a] unchecked-negate (.longValue (.negate (biginteger a)))) (both :uint [^long a] unchecked-int (.intValue (biginteger a))) (both :ubyte [^long a] unchecked-byte (.byteValue (biginteger a))) (both :ushort [^long a] unchecked-short (.shortValue (biginteger a)))
         (both :inc-exact [^long a] m/increment-exact (Math/incrementExact a)) (both :neg-exact [^long a] m/negate-exact (Math/negateExact a))])
(doseq [f l1 a (concat lgs (repeatedly 300 #(.nextLong rnd)))] (f a))
(def d1 [(both :round [^double a] m/round (Math/round a)) (both :ceil [^double a] m/ceil (Math/ceil a)) (both :floor [^double a] m/floor (Math/floor a)) (both :rint [^double a] m/rint (Math/rint a)) (both :signum [^double a] m/signum (Math/signum a)) (both :ulp [^double a] m/ulp (Math/ulp a)) (both :next-up [^double a] m/next-up (Math/nextUp a)) (both :next-down [^double a] m/next-down (Math/nextDown a)) (both :exponent [^double a] m/get-exponent (Math/getExponent a)) (both :cbrt [^double a] m/cbrt (StrictMath/cbrt a)) (both :to-deg [^double a] m/to-degrees (Math/toDegrees a)) (both :log1p [^double a] m/log1p (StrictMath/log1p a)) (both :uinf [^double a] infinite? (Double/isInfinite a)) (both :nan [^double a] NaN? (Double/isNaN a)) (both :abs [^double a] abs (Math/abs a))])
(doseq [f d1 a (concat dbls (repeatedly 300 #(Double/longBitsToDouble (.nextLong rnd))) (repeatedly 300 #(* 1e4 (- (.nextDouble rnd) 0.5))))] (f a))
(def d2 [(both :pow [^double a ^double b] m/pow (StrictMath/pow a b)) (both :atan2 [^double a ^double b] m/atan2 (StrictMath/atan2 a b)) (both :hypot [^double a ^double b] m/hypot (StrictMath/hypot a b)) (both :rem [^double a ^double b] m/IEEE-remainder (Math/IEEEremainder a b)) (both :next-after [^double a ^double b] m/next-after (Math/nextAfter a b)) (both :copy-sign [^double a ^double b] m/copy-sign (Math/copySign a b)) (both :max* [^double a ^double b] max (cond (or (Double/isNaN a) (Double/isNaN b)) ##NaN (> a b) a :else b)) (both :min [^double a ^double b] min (cond (or (Double/isNaN a) (Double/isNaN b)) ##NaN (< a b) a :else b))])
(doseq [f d2 a dbls b dbls :when (not (and (== 0.0 a) (== 0.0 b)))] (f a b)) ; max and min of 0.0 and -0.0 differ between inline and boxed
;; parse-*
(def toks ["1" "0" "9" "-" "+" "." "e" "E" "d" "f" "x" "p" " " "_" "NaN" "Infinity" "\t" "٣" "9223372036854775807" "true" "false" "True" "a" "0x"])
(dotimes [_ (* 4 rounds)]
  (let [s (apply str (repeatedly (ri 5) #(toks (ri (count toks))))) t (fn [f] (try (f) (catch NumberFormatException _ nil)))]
    (chk :parse-long s (parse-long s) (t #(Long/valueOf ^String s))) (chk :parse-double s (some-> (parse-double s) Double/doubleToLongBits) (some-> (t #(Double/valueOf ^String s)) Double/doubleToLongBits)) (chk :parse-boolean s (parse-boolean s) (case s "true" true "false" false nil))))
(println @n "checks; different:") (doseq [[k v] @bad] (println "  " k (pr-str v)))
