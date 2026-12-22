package nl.gn0s1s.baggage

import org.scalacheck._
import org.scalacheck.Prop.forAll

import Generators._

object KeySpec extends Properties("Key") {
  property("provides an empty key") = {
    Key.emptyKey.toBase64 == ""
  }

  property("can be generated from array bytes - example one") = {
    val key = Key(BigInt("fefeffff", 16).toByteArray.drop(1))
    key.toBase64 == "/v7//w=="
  }

  property("can be generated from array bytes - example two") = {
    val key = Key(BigInt("ffffffff", 16).toByteArray.drop(1))
    key.toBase64 == "/////w=="
  }

  property("toString does not reveal the key material") = forAll { key: Key =>
    key.toString == "Key(<redacted>)"
  }

  property("toString of a case class holding a key does not reveal the key material") = {
    val key = Key("supersecret".getBytes)
    case class Holder(key: Key)

    !Holder(key).toString.contains(key.toBase64) && !Holder(key).toString.contains("supersecret")
  }
}
