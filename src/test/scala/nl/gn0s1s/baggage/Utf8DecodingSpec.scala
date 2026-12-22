package nl.gn0s1s.baggage

import java.nio.charset.StandardCharsets.UTF_8
import java.util.Base64
import scala.util.Success

import org.scalacheck._

import claim._
import codec.JwtCodec._

// https://tools.ietf.org/html/rfc7519#section-7.2 (steps 4 and 10): the decoded parts must be valid UTF-8
object Utf8DecodingSpec extends Properties("Utf8Decoding") {
  private def encode(bytes: Array[Byte]): String = Base64.getUrlEncoder.withoutPadding.encodeToString(bytes)

  private def bytes(prefix: String, invalid: Seq[Int], suffix: String): Array[Byte] =
    prefix.getBytes(UTF_8) ++ invalid.map(_.toByte) ++ suffix.getBytes(UTF_8)

  // a truncated sequence, an overlong encoding of NUL, an encoded surrogate, a stray continuation byte and a sequence
  // with an invalid continuation byte (their base64url encodings contain no '-' or '_', so these fail for the UTF-8
  // reason only, not for the base64url one)
  private val invalidSequences = List(Seq(0xc3), Seq(0xc0, 0x80), Seq(0xed, 0xa0, 0x80), Seq(0x80), Seq(0xc3, 0x28))

  property("a payload that is not valid UTF-8 is rejected") = {
    invalidSequences.forall(invalid => decodePayload(encode(bytes("""{"n":"""", invalid, """"}"""))).isFailure)
  }

  property("a header that is not valid UTF-8 is rejected") = {
    invalidSequences.forall(invalid =>
      decodeHeader(encode(bytes("""{"alg":"HS256","typ":"""", invalid, """"}"""))).isFailure
    )
  }

  property("a jwt that is not valid UTF-8 is rejected") = {
    val header  = encode("""{"alg":"none"}""".getBytes(UTF_8))
    val payload = encode(bytes("""{"n":"""", Seq(0xc3), """"}"""))

    JsonWebToken(s"$header.$payload.").isFailure
  }

  property("a payload and header with multi-byte UTF-8 characters are accepted") = {
    val value = "é€"

    decodePayload(encode(s"""{"n":"$value"}""".getBytes(UTF_8))) == Success(Set(PrivateClaim("n", value))) &&
    decodeHeader(encode(s"""{"alg":"HS256","typ":"$value"}""".getBytes(UTF_8))) == Success(
      JoseHeader(algorithm.HS256, Some(value), None)
    )
  }

  property("encoding and decoding claims with non-ASCII characters round-trips") = {
    val claims = Set[Claim](PrivateClaim("n", "é€😀"))

    encodePayload(claims).flatMap(decodePayload) == Success(claims)
  }
}
