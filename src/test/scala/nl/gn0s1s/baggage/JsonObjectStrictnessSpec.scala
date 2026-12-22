package nl.gn0s1s.baggage

import java.nio.charset.StandardCharsets.UTF_8
import java.util.Base64
import scala.util.Success

import org.scalacheck._

import claim._
import codec.JwtCodec._

// https://tools.ietf.org/html/rfc7519#section-7.2 (steps 4 and 10): the header and the payload must be completely
// valid JSON objects, so nothing but whitespace may follow the object
object JsonObjectStrictnessSpec extends Properties("JsonObjectStrictness") {
  private def encode(json: String): String = Base64.getUrlEncoder.withoutPadding.encodeToString(json.getBytes(UTF_8))

  property("payload followed by another object is rejected") = {
    decodePayload(encode("""{"iss":"a"}{"iss":"b"}""")).isFailure
  }

  property("payload followed by garbage is rejected") = {
    List("""{"iss":"a"} garbage""", """{"iss":"a"}}""", """{"iss":"a"},""", """{"iss":"a"}0""").forall(json =>
      decodePayload(encode(json)).isFailure
    )
  }

  property("header followed by garbage is rejected") = {
    List("""{"alg":"HS256"}xyz""", """{"alg":"HS256"}{"alg":"none"}""").forall(json =>
      decodeHeader(encode(json)).isFailure
    )
  }

  property("a jwt with trailing data in its header or payload is rejected") = {
    JsonWebToken(s"${encode("""{"alg":"none"}x""")}.${encode("{}")}.").isFailure &&
    JsonWebToken(s"${encode("""{"alg":"none"}""")}.${encode("{}x")}.").isFailure
  }

  property("trailing whitespace is accepted") = {
    decodePayload(encode("{\"iss\":\"a\"} \t\r\n")) == Success(Set(IssuerClaim("a"))) &&
    decodeHeader(encode("{\"alg\":\"HS256\"}\n")).isSuccess
  }

  property("braces and escaped quotes inside strings and nested objects are not mistaken for the end") = {
    List(
      """{"a":"}{"}"""   -> "}{",
      """{"a":"\"}x"}""" -> "\"}x",
      """{"a":"\\"}"""   -> "\\",
      """{"a":"{"} """   -> "{"
    ).forall { case (json, expected) =>
      decodePayload(encode(json)) == Success(Set(PrivateClaim("a", expected)))
    } && decodePayload(encode("""{"a":{"b":"}"}}""")).isSuccess
  }
}
