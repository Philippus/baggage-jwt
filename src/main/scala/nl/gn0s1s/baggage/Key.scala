package nl.gn0s1s.baggage

import java.util.Base64

case class Key(value: Array[Byte]) {
  def toBase64: String = Base64.getEncoder.encodeToString(value)

  // do not reveal the key material when a key ends up in a log line or an exception message
  override def toString = "Key(<redacted>)"
}

object Key {
  lazy val emptyKey = Key(Array.emptyByteArray)
}
