package nl.gn0s1s.baggage

import java.nio.charset.StandardCharsets.UTF_8
import java.time.Duration
import java.util.Base64
import scala.util.Success

import org.scalacheck._

import claim._

object NumericDateSpec extends Properties("NumericDate") {
  // https://tools.ietf.org/html/rfc7519#section-2 (NumericDate: a JSON numeric value, which may be non-integer)
  private def decodeClaims(payloadJson: String) = {
    val payload = Base64.getUrlEncoder.withoutPadding.encodeToString(payloadJson.getBytes(UTF_8))
    JsonWebToken(s"eyJhbGciOiJub25lIn0.$payload.").flatMap(_.decode).map(_._2)
  }

  property("numeric date claims accept values that do not fit in an Int") = {
    decodeClaims("""{"exp":4102444800,"nbf":2147483648,"iat":-2147483649}""") == Success(
      Set(ExpirationTimeClaim(4102444800L), NotBeforeClaim(2147483648L), IssuedAtClaim(-2147483649L))
    ) && Claim("exp", 4102444800L) == ExpirationTimeClaim(4102444800L)
  }

  property("numeric date claims accept non-integer values, rounding down to whole seconds") = {
    decodeClaims("""{"exp":1300819380.5,"nbf":1300819380.9,"iat":-0.5}""") == Success(
      Set(ExpirationTimeClaim(1300819380L), NotBeforeClaim(1300819380L), IssuedAtClaim(-1L))
    )
  }

  property("numeric date claims reject values that are not a number or out of range") = {
    List("""{"exp":"1300819380"}""", """{"exp":true}""", """{"exp":null}""", """{"exp":1e30}""", """{"nbf":-1e30}""")
      .forall(decodeClaims(_).isFailure)
  }

  property("processor accepts a token that expires after 2038") = {
    val claims = decodeClaims("""{"exp":4102444800}""").get
    ClaimsProcessor.process(claims, Set("exp"), Set.empty[Claim], Duration.ZERO).isSuccess
  }
}
